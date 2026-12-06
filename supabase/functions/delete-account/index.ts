import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

type StorageBucketApi = {
  list: (path: string, options?: { limit?: number; offset?: number }) => Promise<{
    data: Array<{ name: string; id?: string | null; metadata?: Record<string, unknown> | null }> | null;
    error: { message: string } | null;
  }>;
  remove: (paths: string[]) => Promise<{ error: { message: string } | null }>;
};

async function collectObjectPaths(
  storage: StorageBucketApi,
  prefix: string,
): Promise<string[]> {
  const paths: string[] = [];
  for (let offset = 0; ; offset += 100) {
    const { data, error } = await storage.list(prefix, { limit: 100, offset });
    if (error) throw new Error(`Storage listing failed: ${error.message}`);
    if (!data?.length) break;

    for (const entry of data) {
      const path = prefix ? `${prefix}/${entry.name}` : entry.name;
      if (entry.id || entry.metadata) {
        paths.push(path);
      } else {
        paths.push(...await collectObjectPaths(storage, path));
      }
    }
    if (data.length < 100) break;
  }
  return paths;
}

async function removeObjects(
  storage: StorageBucketApi,
  prefix: string,
) {
  const paths = await collectObjectPaths(storage, prefix);
  for (let index = 0; index < paths.length; index += 100) {
    const { error } = await storage.remove(paths.slice(index, index + 100));
    if (error) throw new Error(`Storage deletion failed: ${error.message}`);
  }
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") return json(405, { error: "Method not allowed" });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const authorization = request.headers.get("Authorization");

  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json(500, { error: "Account deletion service is not configured" });
  }
  if (!authorization?.startsWith("Bearer ")) {
    return json(401, { error: "A valid user session is required" });
  }

  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authorization } },
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data: userData, error: userError } = await userClient.auth.getUser();
  if (userError || !userData.user) return json(401, { error: "Session is invalid or expired" });
  const userId = userData.user.id;

  // Pair photos are shared content. Preserve every photo while another
  // member remains; remove the entire pair folder only when this is the last
  // member. If cleanup fails, account and membership remain intact for retry.
  const { data: memberships, error: membershipError } = await admin
    .from("duo_pair_members")
    .select("pair_id")
    .eq("user_id", userId);
  if (membershipError) return json(500, { error: "Could not inspect pair membership" });

  try {
    for (const membership of memberships ?? []) {
      const pairId = membership.pair_id as string;
      const { data: others, error: othersError } = await admin
        .from("duo_pair_members")
        .select("user_id")
        .eq("pair_id", pairId)
        .neq("user_id", userId)
        .limit(1);
      if (othersError) throw new Error("Could not inspect remaining pair members");

      if (!others?.length) {
        await removeObjects(admin.storage.from("duo-private"), pairId);
      }
    }
  } catch (error) {
    return json(500, {
      error: error instanceof Error ? error.message : "Could not remove private media",
      retryable: true,
    });
  }

  const { error: prepareError } = await admin.rpc("duo_prepare_account_deletion", {
    target_user: userId,
  });
  if (prepareError) {
    return json(500, { error: "Could not prepare account data for deletion", retryable: true });
  }

  const { error: deleteError } = await admin.auth.admin.deleteUser(userId);
  if (deleteError) {
    return json(500, {
      error: "Shared data was prepared, but the authentication account could not be deleted. Retry the request.",
      retryable: true,
    });
  }

  return json(200, {
    deleted: true,
    message: "Account deleted. Shared content was retained for any remaining pair member with author attribution anonymized.",
  });
});

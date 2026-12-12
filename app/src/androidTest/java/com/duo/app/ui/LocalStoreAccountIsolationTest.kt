package com.duo.app.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalStoreAccountIsolationTest {
    @Test
    fun clearingPreviousAccountContentPreservesCurrentCredentialsAndOwnerMarker() {
        val store = LocalStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.clearAll()
        store.write("messages", listOf("private message from account A"))
        store.write("memories", listOf("private memory from account A"))
        store.writeText("supabase_user_id", "user-a")
        store.writeText("local_store_owner_user_id", "user-a")
        store.writeText("supabase_access_token", "test-access-token")
        store.writeText("supabase_pair_id", "pair-a")

        store.clearUserContent()

        assertTrue(store.read("messages").isEmpty())
        assertTrue(store.read("memories").isEmpty())
        assertEquals("user-a", store.readText("supabase_user_id"))
        assertEquals("user-a", store.readText("local_store_owner_user_id"))
        assertEquals("test-access-token", store.readText("supabase_access_token"))
        assertEquals("", store.readText("supabase_pair_id"))
        store.clearAll()
    }

    @Test
    fun reopeningStoreWithDifferentSessionOwnerClearsPreviousAccountContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val initial = LocalStore(context)
        initial.clearAll()
        initial.write("messages", listOf("private message from account A"))
        initial.writeText("local_store_owner_user_id", "user-a")
        initial.writeText("supabase_user_id", "user-b")
        initial.writeText("supabase_access_token", "token-for-user-b")

        val reopened = LocalStore(context)

        assertTrue(reopened.read("messages").isEmpty())
        assertEquals("user-b", reopened.readText("local_store_owner_user_id"))
        assertEquals("user-b", reopened.readText("supabase_user_id"))
        assertEquals("token-for-user-b", reopened.readText("supabase_access_token"))
        reopened.clearAll()
    }
}

package com.duo.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuoOutboxWorkerSafetyTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun signedOutWorkerLeavesQueuedOperationsUntouched() = runBlocking {
        withDatabase("duo-outbox-signed-out-test.db") { dao ->
            dao.enqueue(operation("user-a", "pending-a"))
            val environment = FakeEnvironment(userId = "")
            val outcome = DuoOutboxSyncEngine(dao, environment).run()

            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, outcome)
            assertEquals(listOf("pending-a"), dao.pending("user-a").map { it.operationId })
            assertTrue(environment.replayed.isEmpty())
        }
    }

    @Test
    fun accountSwitchReplaysOnlyTheNewAccountsOperations() = runBlocking {
        withDatabase("duo-outbox-account-switch-test.db") { dao ->
            dao.enqueue(operation("user-a", "pending-a"))
            dao.enqueue(operation("user-b", "pending-b"))
            val environment = FakeEnvironment(userId = "user-b")
            val outcome = DuoOutboxSyncEngine(dao, environment).run()

            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, outcome)
            assertEquals(listOf("pending-b"), environment.replayed)
            assertEquals(listOf("pending-a"), dao.pending("user-a").map { it.operationId })
            assertTrue(dao.pending("user-b").isEmpty())
        }
    }

    @Test
    fun expiredRefreshTokenRetainsQueueAndNextSignInCanReplayIt() = runBlocking {
        withDatabase("duo-outbox-expired-session-test.db") { dao ->
            dao.enqueue(operation("user-a", "pending-after-expiry"))
            val environment = FakeEnvironment(
                userId = "user-a",
                refreshTokenValue = "expired-refresh",
                refreshFailure = DuoHttpException(400, "Refresh token expired")
            )

            val firstOutcome = DuoOutboxSyncEngine(dao, environment).run()
            val retained = dao.pending("user-a").single()
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, firstOutcome)
            assertEquals("pending-after-expiry", retained.operationId)
            assertEquals(1, retained.attempts)
            assertFalse(retained.isPermanentFailure)
            assertTrue(environment.replayed.isEmpty())

            environment.refreshFailure = null
            val secondOutcome = DuoOutboxSyncEngine(dao, environment).run()
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, secondOutcome)
            assertTrue(dao.pending("user-a").isEmpty())
            assertEquals(listOf("pending-after-expiry"), environment.replayed)
        }
    }

    @Test
    fun temporaryNetworkFailureReturnsRetryAndDoesNotDiscardOperation() = runBlocking {
        withDatabase("duo-outbox-network-retry-test.db") { dao ->
            dao.enqueue(operation("user-a", "retry-me"))
            val environment = FakeEnvironment(
                userId = "user-a",
                replayFailure = java.io.IOException("Network unavailable")
            )

            val outcome = DuoOutboxSyncEngine(dao, environment).run()
            val retained = dao.pending("user-a").single()
            assertEquals(DuoOutboxWorkerOutcome.RETRY, outcome)
            assertEquals(1, retained.attempts)
            assertFalse(retained.isPermanentFailure)

            environment.replayFailure = null
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, DuoOutboxSyncEngine(dao, environment).run())
            assertTrue(dao.pending("user-a").isEmpty())
        }
    }

    @Test
    fun unauthorizedReplayWaitsForReauthenticationWithoutDeletingOperation() = runBlocking {
        withDatabase("duo-outbox-unauthorized-test.db") { dao ->
            dao.enqueue(operation("user-a", "needs-auth"))
            val environment = FakeEnvironment(
                userId = "user-a",
                replayFailure = DuoHttpException(401, "Session expired")
            )

            val outcome = DuoOutboxSyncEngine(dao, environment).run()
            val retained = dao.pending("user-a").single()
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, outcome)
            assertEquals(1, retained.attempts)
            assertFalse(retained.isPermanentFailure)

            environment.replayFailure = null
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, DuoOutboxSyncEngine(dao, environment).run())
            assertTrue(dao.pending("user-a").isEmpty())
        }
    }

    @Test
    fun refreshForAnotherAccountNeverReplaysOrMutatesTheQueue() = runBlocking {
        withDatabase("duo-outbox-refresh-owner-test.db") { dao ->
            dao.enqueue(operation("user-a", "owned-by-a"))
            val environment = FakeEnvironment(
                userId = "user-a",
                refreshTokenValue = "refresh",
                sessionUserId = "user-b"
            )

            val outcome = DuoOutboxSyncEngine(dao, environment).run()
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, outcome)
            assertTrue(environment.replayed.isEmpty())
            assertEquals(0, dao.pending("user-a").single().attempts)
        }
    }

    @Test
    fun accountSwitchDuringRefreshStopsReplay() = runBlocking {
        withDatabase("duo-outbox-refresh-race-test.db") { dao ->
            dao.enqueue(operation("user-a", "owned-by-a"))
            val environment = FakeEnvironment(
                userId = "user-a",
                refreshTokenValue = "refresh",
                switchUserIdAfterRefresh = "user-b"
            )

            val outcome = DuoOutboxSyncEngine(dao, environment).run()
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, outcome)
            assertTrue(environment.replayed.isEmpty())
            assertEquals(0, dao.pending("user-a").single().attempts)
        }
    }


    @Test
    fun transientReplayTimeoutReturnsRetryAndRetainsOperation() = runBlocking {
        withDatabase("duo-outbox-replay-timeout-test.db") { dao ->
            dao.enqueue(operation("user-a", "retry-after-timeout"))
            val environment = FakeEnvironment(
                userId = "user-a",
                replayFailure = DuoHttpException(408, "Request timed out")
            )

            val outcome = DuoOutboxSyncEngine(dao, environment).run()
            val retained = dao.pending("user-a").single()
            assertEquals(DuoOutboxWorkerOutcome.RETRY, outcome)
            assertEquals(1, retained.attempts)
            assertFalse(retained.isPermanentFailure)

            environment.replayFailure = null
            assertEquals(DuoOutboxWorkerOutcome.SUCCESS, DuoOutboxSyncEngine(dao, environment).run())
            assertTrue(dao.pending("user-a").isEmpty())
        }
    }

    @Test
    fun workerCancellationPropagatesWithoutRecordingAFalseFailure() = runBlocking {
        withDatabase("duo-outbox-cancellation-test.db") { dao ->
            dao.enqueue(operation("user-a", "cancel-me"))
            val environment = FakeEnvironment(
                userId = "user-a",
                replayFailure = CancellationException("Worker stopped")
            )

            var cancelled = false
            try {
                DuoOutboxSyncEngine(dao, environment).run()
            } catch (_: CancellationException) {
                cancelled = true
            }
            assertTrue(cancelled)
            assertEquals(0, dao.pending("user-a").single().attempts)
        }
    }

    @Test
    fun workerPolicyRecognizesAccountAndAuthenticationBoundaries() {
        assertFalse(DuoOutboxWorkerPolicy.hasSignedInAccount(""))
        assertTrue(DuoOutboxWorkerPolicy.hasSignedInAccount("user-a"))
        assertTrue(DuoOutboxWorkerPolicy.belongsToCurrentAccount("user-a", "user-a"))
        assertFalse(DuoOutboxWorkerPolicy.belongsToCurrentAccount("user-b", "user-a"))
        assertTrue(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(400))
        assertTrue(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(401))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(408))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(425))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(429))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(503))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(null))
    }


    @Test
    fun clearingOneAccountDoesNotDiscardOtherAccountsOperationsOrCache() = runBlocking {
        withDatabase("duo-outbox-clear-owner-test.db") { dao ->
            dao.enqueue(operation("user-a", "delete-a"))
            dao.enqueue(operation("user-b", "keep-b"))

            dao.clearForUser("user-a")

            assertTrue(dao.pending("user-a").isEmpty())
            assertEquals(listOf("keep-b"), dao.pending("user-b").map { it.operationId })
        }

        withCacheDatabase("duo-cache-clear-owner-test.db") { dao ->
            dao.put(
                CachedDuoResponse(
                    cacheKey = "user-a:tasks:pair-a",
                    ownerUserId = "user-a",
                    pairId = "pair-a",
                    payloadJson = "[]",
                    cachedAtMillis = 1L
                )
            )
            dao.put(
                CachedDuoResponse(
                    cacheKey = "user-b:tasks:pair-b",
                    ownerUserId = "user-b",
                    pairId = "pair-b",
                    payloadJson = "[{\"owner\":\"b\"}]",
                    cachedAtMillis = 2L
                )
            )

            dao.clearForUser("user-a")

            assertNull(dao.get("user-a:tasks:pair-a", "user-a", "pair-a"))
            assertEquals("[{\"owner\":\"b\"}]", dao.get("user-b:tasks:pair-b", "user-b", "pair-b"))
        }
    }

    @Test
    fun cachedResponsesRemainScopedToTheRequestingAccount() = runBlocking {
        withCacheDatabase("duo-cache-owner-test.db") { dao ->
            dao.put(
                CachedDuoResponse(
                    cacheKey = "user-a:tasks:pair-a",
                    ownerUserId = "user-a",
                    pairId = "pair-a",
                    payloadJson = "[{\"owner\":\"a\"}]",
                    cachedAtMillis = 1L
                )
            )
            dao.put(
                CachedDuoResponse(
                    cacheKey = "user-b:tasks:pair-a",
                    ownerUserId = "user-b",
                    pairId = "pair-a",
                    payloadJson = "[{\"owner\":\"b\"}]",
                    cachedAtMillis = 2L
                )
            )

            assertNull(dao.get("user-a:tasks:pair-a", "user-b", "pair-a"))
            assertEquals("[{\"owner\":\"a\"}]", dao.get("user-a:tasks:pair-a", "user-a", "pair-a"))
            assertEquals("[{\"owner\":\"b\"}]", dao.get("user-b:tasks:pair-a", "user-b", "pair-a"))
        }
    }

    private suspend fun withDatabase(name: String, block: suspend (DuoOutboxDao) -> Unit) {
        context.deleteDatabase(name)
        SQLiteDatabase.loadLibs(context)
        val db = Room.databaseBuilder(context, DuoOutboxDatabase::class.java, name)
            .openHelperFactory(SupportFactory(SQLiteDatabase.getBytes("worker-safety-test".toCharArray())))
            .addMigrations(DuoOutboxDatabase.MIGRATION_1_2, DuoOutboxDatabase.MIGRATION_2_3)
            .build()
        try {
            block(db.outbox())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }


    private suspend fun withCacheDatabase(name: String, block: suspend (DuoCacheDao) -> Unit) {
        context.deleteDatabase(name)
        SQLiteDatabase.loadLibs(context)
        val db = Room.databaseBuilder(context, DuoOutboxDatabase::class.java, name)
            .openHelperFactory(SupportFactory(SQLiteDatabase.getBytes("cache-owner-test".toCharArray())))
            .addMigrations(DuoOutboxDatabase.MIGRATION_1_2, DuoOutboxDatabase.MIGRATION_2_3)
            .build()
        try {
            block(db.cache())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    private fun operation(owner: String, id: String) = PendingDuoOperation(
        operationId = id,
        ownerUserId = owner,
        path = "/rest/v1/duo_tasks",
        payloadJson = "{}",
        preferHeader = "return=minimal",
        createdAtMillis = id.hashCode().toLong()
    )

    private class FakeEnvironment(
        private var userId: String,
        private var refreshTokenValue: String = "",
        private var accessTokenValue: String = "test-access-token",
        var refreshFailure: Exception? = null,
        var replayFailure: Exception? = null,
        private var sessionUserId: String? = userId,
        private var switchUserIdAfterRefresh: String? = null
    ) : DuoOutboxWorkerEnvironment {
        val replayed = mutableListOf<String>()

        override fun currentUserId() = userId
        override fun refreshToken() = refreshTokenValue
        override fun accessToken() = accessTokenValue

        override fun persistSession(session: DuoAuthSession) {
            session.accessToken?.let { accessTokenValue = it }
            session.refreshToken?.let { refreshTokenValue = it }
            session.userId?.let { sessionUserId = it }
        }

        override suspend fun refreshSession(refreshToken: String): DuoAuthSession {
            refreshFailure?.let { throw it }
            switchUserIdAfterRefresh?.let { userId = it }
            return DuoAuthSession("refreshed-access-token", "rotated-refresh-token", sessionUserId)
        }

        override suspend fun replay(operation: PendingDuoOperation, accessToken: String) {
            replayed += operation.operationId
            replayFailure?.let { throw it }
        }
    }
}

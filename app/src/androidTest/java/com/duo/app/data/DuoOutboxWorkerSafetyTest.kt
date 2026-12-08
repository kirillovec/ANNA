package com.duo.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuoOutboxWorkerSafetyTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun queuedOperationsRemainScopedToTheirOriginalAccount() = runBlocking {
        val dbName = "duo-outbox-owner-safety-test.db"
        context.deleteDatabase(dbName)
        SQLiteDatabase.loadLibs(context)
        val db = Room.databaseBuilder(context, DuoOutboxDatabase::class.java, dbName)
            .openHelperFactory(SupportFactory(SQLiteDatabase.getBytes("owner-safety-test".toCharArray())))
            .addMigrations(DuoOutboxDatabase.MIGRATION_1_2, DuoOutboxDatabase.MIGRATION_2_3)
            .build()
        try {
            val dao = db.outbox()
            dao.enqueue(operation("user-a", "operation-a"))
            dao.enqueue(operation("user-b", "operation-b"))

            assertEquals(listOf("operation-a"), dao.pending("user-a").map { it.operationId })
            assertEquals(listOf("operation-b"), dao.pending("user-b").map { it.operationId })

            // Switching to another account must not mark, delete, or replay user A's work.
            assertEquals(listOf("operation-b"), dao.pending("user-b").map { it.operationId })
            assertEquals(listOf("operation-a"), dao.pending("user-a").map { it.operationId })
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun expiredSessionLeavesOperationsRetryableForNextSignIn() = runBlocking {
        val dbName = "duo-outbox-expired-session-test.db"
        context.deleteDatabase(dbName)
        SQLiteDatabase.loadLibs(context)
        val db = Room.databaseBuilder(context, DuoOutboxDatabase::class.java, dbName)
            .openHelperFactory(SupportFactory(SQLiteDatabase.getBytes("expired-session-test".toCharArray())))
            .addMigrations(DuoOutboxDatabase.MIGRATION_1_2, DuoOutboxDatabase.MIGRATION_2_3)
            .build()
        try {
            val dao = db.outbox()
            dao.enqueue(operation("user-a", "pending-after-expiry"))
            dao.recordFailure("pending-after-expiry", "Refresh token expired", permanent = false)

            val pending = dao.pending("user-a")
            assertEquals(1, pending.size)
            assertEquals("pending-after-expiry", pending.single().operationId)
            assertEquals(1, pending.single().attempts)
            assertFalse(pending.single().isPermanentFailure)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun workerPolicyWaitsForTheOwningAccountAndReauthentication() {
        assertFalse(DuoOutboxWorkerPolicy.hasSignedInAccount(""))
        assertTrue(DuoOutboxWorkerPolicy.hasSignedInAccount("user-a"))
        assertTrue(DuoOutboxWorkerPolicy.belongsToCurrentAccount("user-a", "user-a"))
        assertFalse(DuoOutboxWorkerPolicy.belongsToCurrentAccount("user-b", "user-a"))
        assertTrue(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(400))
        assertTrue(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(401))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(429))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(503))
        assertFalse(DuoOutboxWorkerPolicy.requiresInteractiveSignIn(null))
    }

    private fun operation(owner: String, id: String) = PendingDuoOperation(
        operationId = id,
        ownerUserId = owner,
        path = "/rest/v1/duo_tasks",
        payloadJson = "{}",
        preferHeader = "return=minimal",
        createdAtMillis = id.hashCode().toLong()
    )
}

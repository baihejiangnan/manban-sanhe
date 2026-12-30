package com.manbansanhe.app.security

import androidx.fragment.app.FragmentActivity
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.security.lock.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockTest {
    private class Fake : LockVault, LockAuthentication {
        var stored = Json.encodeToString(LockRecord.disabled)
        var failWrite = false
        var device = false
        var prompts = 0
        var bio = CompletableDeferred<Boolean>()
        override fun read() = Json.decodeFromString<LockRecord>(stored)
        override fun save(record: LockRecord) {
            if (failWrite) throw IOException()
            stored = Json.encodeToString(record)
        }
        override fun reset() = save(LockRecord.disabled)
        override fun bind(host: FragmentActivity) = Unit
        override suspend fun enroll() = ByteArray(12) to ByteArray(bioCheck.size + 16)
        override suspend fun biometric(record: LockRecord) = withContext(NonCancellable) { bio.await() }
        override suspend fun deviceCredential(): Boolean { prompts++; return device }
    }

    private val fake = Fake()
    private var now = 1_000L
    private fun TestScope.manager() = DefaultAppLockManager(fake, fake, backgroundScope, { now },
        StandardTestDispatcher(testScheduler))
    private val link = PendingDeepLink(1, EditionKey(Source.JM, "001"))
    private fun change() = LockChange(null, LockMethod.PIN, "0012".toCharArray(), "9876".toCharArray(), false)

    @Test fun coldStartDuressAndFifo() = runTest {
        val lock = manager()
        assertEquals(Gate.Checking, lock.gate.value)
        lock.enqueue(link)
        assertNull(lock.peek())
        lock.foreground()
        assertEquals(Gate.Open, lock.gate.value)
        val c = change()
        lock.configure(c)
        assertTrue(c.primary!!.all { it == '\u0000' } && c.duress!!.all { it == '\u0000' })
        lock.enqueue(link.copy(id = 2))
        lock.enqueue(link)
        assertTrue(lock.gate.value is Gate.Locked)
        lock.acknowledge(1)
        lock.verify("9876".toCharArray())
        assertEquals(Gate.Woodfish(0), lock.gate.value)
        lock.tapWoodfish()
        lock.background()
        lock.foreground()
        lock.leaveWoodfish(1199)
        assertEquals(Gate.Woodfish(1), lock.gate.value)
        assertNull(lock.peek())
        val fresh = manager()
        fresh.foreground()
        assertTrue(fresh.gate.value is Gate.Locked)
        lock.leaveWoodfish(1200)
        assertTrue(lock.gate.value is Gate.Locked)
        val attempt = "0012".toCharArray()
        lock.verify(attempt)
        assertTrue(attempt.all { it == '\u0000' })
        assertEquals(link, lock.peek())
        lock.acknowledge(2)
        assertEquals(link, lock.peek())
        lock.acknowledge(1)
        assertEquals(2L, lock.peek()!!.id)
        lock.acknowledge(2)
        lock.enqueue(link)
        assertNull(lock.peek())
        lock.background()
        assertEquals(Gate.Checking, lock.gate.value)
    }

    @Test fun throttleSurvivesRestartAndPatternAddsMiddlePoints() = runTest {
        val lock = manager()
        lock.foreground()
        lock.configure(LockChange(null, LockMethod.PATTERN, "028".toCharArray(), null, false))
        lock.background()
        lock.foreground()
        repeat(5) { lock.verify("0367".toCharArray()) }
        assertEquals(30_000L, (lock.gate.value as Gate.Locked).retryAfterMs)
        val fresh = manager()
        fresh.foreground()
        fresh.verify("01258".toCharArray())
        assertEquals(5, fake.read().failures)
        now += 30_000
        fresh.verify("0367".toCharArray())
        assertEquals(60_000L, (fresh.gate.value as Gate.Locked).retryAfterMs)
        now += 60_000
        fresh.verify("01258".toCharArray())
        assertEquals(Gate.Open, fresh.gate.value)
        assertEquals(0, fake.read().failures)
        val disable = LockChange("028".toCharArray(), null, null, null, false)
        fresh.configure(disable)
        assertTrue(disable.current!!.all { it == '\u0000' })
        assertFalse(fake.read().enabled)
    }

    @Test fun corruptLockRequiresTwoStepsAndDeviceProof() = runTest {
        val lock = manager()
        lock.enqueue(link)
        fake.stored = "[]"
        lock.foreground()
        assertEquals(0, (lock.gate.value as Gate.Recovery).step)
        lock.confirmRecovery()
        runCurrent()
        assertEquals(0, fake.prompts)
        lock.startRecovery()
        assertEquals(1, (lock.gate.value as Gate.Recovery).step)
        lock.confirmRecovery()
        runCurrent()
        assertTrue(lock.gate.value is Gate.Recovery)
        assertEquals("[]", fake.stored)
        fake.device = true
        fake.failWrite = true
        lock.startRecovery()
        lock.confirmRecovery()
        runCurrent()
        assertTrue(lock.gate.value is Gate.Recovery)
        fake.failWrite = false
        lock.startRecovery()
        lock.confirmRecovery()
        runCurrent()
        assertEquals(Gate.Open, lock.gate.value)
        assertNull(lock.peek())
        assertFalse(fake.read().enabled)
    }

    @Test fun contradictoryEnvelopeAndWriteFailureStayClosed() = runTest {
        val lock = manager()
        lock.foreground()
        val bad = LockChange(null, LockMethod.PIN, "１２３４".toCharArray(), null, false)
        assertTrue(runCatching { lock.configure(bad) }.isFailure)
        assertTrue(bad.primary!!.all { it == '\u0000' })
        lock.configure(change())
        lock.background()
        lock.foreground()
        fake.failWrite = true
        assertTrue(runCatching { lock.verify("0012".toCharArray()) }.isFailure)
        assertTrue(lock.gate.value is Gate.Recovery)
        fake.stored = fake.stored.replace("\"enabled\":true", "\"enabled\":false")
        val other = manager()
        other.foreground()
        assertTrue(other.gate.value is Gate.Recovery)
    }

    @Test fun oldBiometricCallbackCannotOpenNewSession() = runTest {
        val lock = manager()
        lock.foreground()
        lock.configure(LockChange(null, LockMethod.PIN, "0012".toCharArray(), null, true))
        lock.background()
        lock.foreground()
        lock.authenticate()
        runCurrent()
        lock.background()
        lock.foreground()
        fake.bio.complete(true)
        runCurrent()
        assertTrue(lock.gate.value is Gate.Locked)
        lock.authenticate()
        runCurrent()
        assertEquals(Gate.Open, lock.gate.value)
    }

    @Test fun verifyCurrentForConfig_checksPrimaryWithoutLockingOutAndWipesInput() = runTest {
        val lock = manager()
        lock.foreground()
        lock.configure(LockChange(null, LockMethod.PIN, "2580".toCharArray(), "9999".toCharArray(), false))
        assertEquals(Gate.Open, lock.gate.value)

        val wrong = "1111".toCharArray()
        assertFalse(lock.verifyCurrentForConfig(wrong))
        assertTrue(wrong.all { it == '\u0000' })
        assertEquals(Gate.Open, lock.gate.value)

        val duress = "9999".toCharArray()
        assertFalse(lock.verifyCurrentForConfig(duress))
        assertTrue(duress.all { it == '\u0000' })
        assertEquals(Gate.Open, lock.gate.value)

        val right = "2580".toCharArray()
        assertTrue(lock.verifyCurrentForConfig(right))
        assertTrue(right.all { it == '\u0000' })
        assertEquals(Gate.Open, lock.gate.value)
    }
}

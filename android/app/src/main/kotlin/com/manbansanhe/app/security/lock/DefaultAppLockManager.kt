package com.manbansanhe.app.security.lock

import androidx.fragment.app.FragmentActivity
import com.manbansanhe.app.contract.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DefaultAppLockManager(
    private val vault: LockVault,
    private val auth: LockAuthentication,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val worker: CoroutineDispatcher = Dispatchers.IO
) : AppLockManager {
    private val state = MutableStateFlow<Gate>(Gate.Checking)
    private val lockInfo = MutableStateFlow<LockInfo?>(null)
    override val gate = state.asStateFlow()
    override val info = lockInfo.asStateFlow()

    private val serial = Mutex()
    private val links = ArrayDeque<PendingDeepLink>()
    private val seen = mutableSetOf<Long>()
    private var epoch = 0L
    private var visible = false
    private var record: LockRecord? = null
    private var prompt: Job? = null
    private var timer: Job? = null

    @Synchronized private fun invalidate() {
        epoch++
        prompt?.cancel()
        prompt = null
        timer?.cancel()
        timer = null
    }

    @Synchronized override fun background() {
        visible = false
        invalidate()
        if (state.value !is Gate.Woodfish && state.value !is Gate.Recovery) state.value = Gate.Checking
    }

    @Synchronized private fun current(id: Long) = visible && epoch == id

    @Synchronized private fun recovery(reason: String) {
        invalidate()
        record = null
        lockInfo.value = null
        links.clear()
        state.value = Gate.Recovery(reason, 0)
    }

    private fun LockRecord.remaining() = (retryAtMs - now()).coerceAtLeast(0)

    @Synchronized private fun locked(r: LockRecord, failed: Boolean = false) {
        timer?.cancel()
        val wait = r.remaining()
        state.value = Gate.Locked(checkNotNull(r.method), r.biometric, wait, failed)
        if (wait > 0) {
            val id = epoch
            timer = scope.launch {
                delay(wait)
                synchronized(this@DefaultAppLockManager) {
                    if (current(id) && state.value is Gate.Locked) locked(r, failed)
                }
            }
        }
    }

    @Synchronized private fun remember(r: LockRecord) {
        record = r
        lockInfo.value = LockInfo(r.method, r.duress != null, r.biometric)
    }

    override suspend fun foreground() {
        val id = synchronized(this) {
            visible = true
            if (state.value is Gate.Woodfish || state.value is Gate.Recovery) return
            invalidate()
            state.value = Gate.Checking
            epoch
        }
        withContext(worker) {
            serial.withLock {
                if (!current(id)) return@withLock
                try {
                    val r = vault.read()
                    synchronized(this@DefaultAppLockManager) {
                        if (current(id)) {
                            remember(r)
                            if (r.enabled) locked(r) else state.value = Gate.Open
                        }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    synchronized(this@DefaultAppLockManager) {
                        if (current(id)) recovery("应用锁文件或密钥无法验证。重置将移除应用锁，保留本地书架。")
                    }
                }
            }
        }
    }

    @Synchronized override fun enqueue(link: PendingDeepLink) {
        require(link.key.remoteId.isNotEmpty())
        if (!seen.add(link.id) || state.value is Gate.Recovery) return
        links.addLast(link)
        val r = record
        if (visible && r?.enabled == true && (state.value == Gate.Open || state.value is Gate.Locked)) {
            invalidate()
            locked(r)
        }
    }

    @Synchronized override fun peek() =
        if (visible && state.value == Gate.Open) links.firstOrNull() else null

    @Synchronized override fun acknowledge(id: Long) {
        if (peek()?.id == id) links.removeFirst()
    }

    // The mutex serializes storage. A synchronous background event always wins publication.
    private fun persist(id: Long, next: LockRecord, publish: () -> Unit) {
        if (!current(id)) return
        try { vault.save(next) }
        catch (e: Exception) {
            recovery("锁记录写入或校验失败，请通过设备凭据恢复。")
            throw e
        }
        synchronized(this) {
            if (current(id)) {
                remember(next)
                publish()
            } else if (visible && state.value !is Gate.Recovery) {
                remember(next)
                if (next.enabled && state.value !is Gate.Woodfish) locked(next)
            }
        }
    }

    private enum class Match { PRIMARY, DURESS, INVALID }

    private fun checkSecret(r: LockRecord, value: CharArray): Match {
        val normalized = normalize(r.method!!, value)
        val secret = normalized ?: CharArray(4)
        try {
            val primary = r.primary!!.matches(secret)
            val duress = (r.duress ?: r.primary).matches(secret)
            return when {
                normalized == null -> Match.INVALID
                primary -> Match.PRIMARY
                duress && r.duress != null -> Match.DURESS
                else -> Match.INVALID
            }
        } finally { secret.fill('\u0000') }
    }

    private fun failed(id: Long, r: LockRecord) {
        val errors = if (r.failures == Int.MAX_VALUE) Int.MAX_VALUE else r.failures + 1
        val timeout = if (errors < 5) 0L else now() + minOf(300_000L, 30_000L shl minOf(4, errors - 5))
        val next = r.copy(failures = errors, retryAtMs = timeout)
        persist(id, next) { invalidate(); locked(next, true) }
    }

    private fun success(id: Long, r: LockRecord, duress: Boolean) {
        persist(id, r.copy(failures = 0, retryAtMs = 0)) {
            invalidate()
            state.value = if (duress) Gate.Woodfish(0) else Gate.Open
        }
    }

    override suspend fun verify(value: CharArray) {
        try {
            val id = synchronized(this) { if (state.value !is Gate.Locked) return; epoch }
            withContext(worker) {
                serial.withLock {
                    val r = synchronized(this@DefaultAppLockManager) {
                        if (!current(id) || state.value !is Gate.Locked) return@withLock
                        checkNotNull(record)
                    }
                    if (r.remaining() > 0) return@withLock
                    when (checkSecret(r, value)) {
                        Match.INVALID -> failed(id, r)
                        Match.PRIMARY -> success(id, r, false)
                        Match.DURESS -> success(id, r, true)
                    }
                }
            }
        } finally { value.fill('\u0000') }
    }

    /**
     * 设置页专用：在已解锁（Gate.Open）状态下即时核验用户输入的当前主凭据是否正确。
     * 验证失败仅返回 false，绝不触发 lock 门禁踢出设置页；无论结果如何都会擦除入参内存。
     */
    suspend fun verifyCurrentForConfig(value: CharArray): Boolean {
        try {
            val id = synchronized(this) {
                if (!visible || state.value != Gate.Open) return false
                epoch
            }
            return withContext(worker) {
                serial.withLock {
                    val r = synchronized(this@DefaultAppLockManager) {
                        if (!current(id) || state.value != Gate.Open) return@withLock false
                        record ?: return@withLock false
                    }
                    if (!r.enabled) true else checkSecret(r, value) == Match.PRIMARY
                }
            }
        } finally {
            value.fill('\u0000')
        }
    }

    override suspend fun configure(change: LockChange) {
        try {
            val id = synchronized(this) { check(visible && state.value == Gate.Open); epoch }
            withContext(worker) {
                serial.withLock {
                    val r = synchronized(this@DefaultAppLockManager) {
                        check(current(id) && state.value == Gate.Open)
                        checkNotNull(record)
                    }
                    if (r.enabled && checkSecret(r, requireNotNull(change.current)) != Match.PRIMARY) {
                        failed(id, r)
                        throw IllegalArgumentException("原凭证错误")
                    }
                    val method = change.method
                    val next = if (method == null) {
                        require(change.primary == null && change.duress == null && !change.biometric)
                        LockRecord.disabled
                    } else {
                        val main = requireNotNull(normalize(method, requireNotNull(change.primary))) { "新凭证无效" }
                        var alt: CharArray? = null
                        try {
                            alt = change.duress?.let { requireNotNull(normalize(method, it)) { "胁迫凭证无效" } }
                            require(!main.contentEquals(alt)) { "两种凭证必须不同" }
                            val primary = Verifier.create(main)
                            val duress = alt?.let { Verifier.create(it) }
                            check(current(id))
                            val bio = if (change.biometric) auth.enroll() else null
                            LockRecord(true, method, primary, duress, change.biometric,
                                bio?.first, bio?.second, 0, 0)
                        } finally {
                            main.fill('\u0000')
                            alt?.fill('\u0000')
                        }
                    }
                    check(current(id))
                    persist(id, next) { invalidate(); state.value = Gate.Open }
                }
            }
        } finally { change.wipe() }
    }

    @Synchronized override fun authenticate(host: FragmentActivity) {
        auth.bind(host)
        authenticate()
    }

    @Synchronized internal fun authenticate() {
        val r = record ?: return
        if (!visible || state.value !is Gate.Locked || !r.biometric || r.remaining() > 0 || prompt?.isActive == true) return
        val id = epoch
        prompt = scope.launch(worker) {
            val valid = try { auth.biometric(r) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                synchronized(this@DefaultAppLockManager) {
                    if (current(id) && state.value is Gate.Locked) {
                        state.value = Gate.Locked(r.method!!, false, 0, true)
                        lockInfo.value = LockInfo(r.method, r.duress != null, false)
                    }
                }
                false
            }
            if (valid) serial.withLock {
                if (current(id) && state.value is Gate.Locked) success(id, r, false)
            }
        }
    }

    @Synchronized override fun tapWoodfish() {
        val fish = state.value as? Gate.Woodfish ?: return
        if (visible) state.value = Gate.Woodfish(fish.merit + 1)
    }

    @Synchronized override fun leaveWoodfish(heldMs: Long) {
        if (visible && state.value is Gate.Woodfish && heldMs >= 1200) {
            invalidate()
            locked(checkNotNull(record))
        }
    }

    @Synchronized override fun startRecovery() {
        val gate = state.value as? Gate.Recovery ?: return
        if (visible && gate.step == 0) state.value = gate.copy(step = 1)
    }

    @Synchronized override fun confirmRecovery(host: FragmentActivity) {
        auth.bind(host)
        confirmRecovery()
    }

    @Synchronized internal fun confirmRecovery() {
        val gate = state.value as? Gate.Recovery ?: return
        if (!visible || gate.step != 1 || prompt?.isActive == true) return
        val id = epoch
        prompt = scope.launch(worker) {
            try {
                if (!auth.deviceCredential()) {
                    synchronized(this@DefaultAppLockManager) {
                        if (current(id)) state.value = Gate.Recovery("设备凭据不可用或已取消。清除应用数据会丢失本地数据。", 0)
                    }
                    return@launch
                }
                serial.withLock {
                    if (!current(id)) return@withLock
                    vault.reset()
                    val checked = vault.read()
                    check(!checked.enabled)
                    synchronized(this@DefaultAppLockManager) {
                        if (current(id)) {
                            invalidate()
                            links.clear()
                            remember(checked)
                            state.value = Gate.Open
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                synchronized(this@DefaultAppLockManager) {
                    if (current(id)) recovery("无法验证设备凭据或重置锁。清除应用数据会丢失本地数据。")
                }
            }
        }
    }
}

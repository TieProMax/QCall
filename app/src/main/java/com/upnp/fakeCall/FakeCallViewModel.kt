package com.upnp.fakeCall

import android.Manifest
import android.app.Application
import android.content.ContentUris
import android.os.Build
import com.upnp.fakeCall.R
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.telecom.TelecomManager
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class ScheduleKind {
    PRESET,
    CUSTOM_COUNTDOWN,
    CUSTOM_EXACT
}

enum class CallerInputMode {
    MANUAL,
    CONTACT
}

data class CallContact(
    val id: Long,
    val displayName: String,
    val phoneNumber: String,
    val photoUri: String = "",
    val avatarBase64: String = ""
)

data class CustomPreset(
    val kind: ScheduleKind,
    val minutes: Int = 0,
    val seconds: Int = 0,
    val hour: Int = 0,
    val minute: Int = 0
)

data class SimProviderOption(
    val subscriptionId: Int,
    val displayName: String,
    val carrierName: String,
    val slotIndex: Int
)

enum class AnswerAudioMode {
    SILENT,
    AUDIO_FILE
}

data class FakeCallUiState(
    val isOnboardingComplete: Boolean = false,
    // 来电显示方式：应用内模式不需要启用通话账户，界面判断要不要提示"去启用"全看这个。
    val callUiMode: CallUIMode = CallUIMode.IN_APP,
    val providerName: String = "",
    val callerName: String = "",
    val callerNumber: String = "",
    val isPrivateNumber: Boolean = false,
    val callerInputMode: CallerInputMode = CallerInputMode.MANUAL,
    val selectedContact: CallContact? = null,
    val pinnedContacts: List<CallContact> = emptyList(),
    val recentContacts: List<CallContact> = emptyList(),
    val selectedDelaySeconds: Int = 10,
    val scheduleKind: ScheduleKind = ScheduleKind.PRESET,
    val customCountdownMinutes: Int = 2,
    val customCountdownSeconds: Int = 30,
    val customExactHour: Int = 14,
    val customExactMinute: Int = 45,
    val customPresets: List<CustomPreset> = emptyList(),
    val answerAudioMode: AnswerAudioMode = AnswerAudioMode.SILENT,
    val selectedAudioUri: String = "",
    val selectedAudioName: String = "",
    val hasRequiredPermissions: Boolean = false,
    val isProviderEnabled: Boolean = false,
    val isTimerRunning: Boolean = false,
    val timerEndsAtMillis: Long = 0L,
    val statusMessage: String = "",
    val callRingTimeoutSeconds: Int = 45,
    val alarmRingTimeoutSeconds: Int = 0,
    val alarmModeItems: List<AlarmModeItem> = emptyList(),
    val startupUpdate: ReleaseInfo? = null
)

class FakeCallViewModel(application: Application) : AndroidViewModel(application) {

    private fun str(id: Int, vararg args: Any): String =
        AppLocale.wrap(getApplication()).getString(id, *args)

    private val telecomHelper = TelecomHelper(application)
    private val prefs = application.getSharedPreferences(PREFS_NAME, 0)
    private val updateChecker = UpdateChecker()
    private val initialAlarmModeItems = AlarmModeRepository.load(application)
    private val initialPinnedContacts = parseContactList(prefs.getString(KEY_PINNED_CONTACTS, "").orEmpty())
    private val initialRecentContacts = pruneRecentContacts(
        recentContacts = parseContactList(prefs.getString(KEY_RECENT_CONTACTS, "").orEmpty()),
        pinnedContacts = initialPinnedContacts
    )

    private val _uiState = MutableStateFlow(
        FakeCallUiState(
            isOnboardingComplete = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false),
            providerName = prefs.getString(KEY_PROVIDER_NAME, application.getString(R.string.default_provider_name)).orEmpty(),
            callerName = prefs.getString(KEY_CALLER_NAME, "").orEmpty(),
            callerNumber = prefs.getString(KEY_CALLER_NUMBER, "").orEmpty(),
            isPrivateNumber = prefs.getBoolean(KEY_PRIVATE_NUMBER, false),
            callerInputMode = runCatching {
                CallerInputMode.valueOf(
                    prefs.getString(KEY_CALLER_INPUT_MODE, CallerInputMode.MANUAL.name).orEmpty()
                )
            }.getOrDefault(CallerInputMode.MANUAL),
            selectedContact = parseContact(prefs.getString(KEY_SELECTED_CONTACT, "").orEmpty()),
            pinnedContacts = initialPinnedContacts,
            recentContacts = initialRecentContacts,
            selectedDelaySeconds = prefs.getInt(KEY_DELAY_SECONDS, 10),
            scheduleKind = runCatching {
                ScheduleKind.valueOf(
                    prefs.getString(KEY_SCHEDULE_KIND, ScheduleKind.PRESET.name).orEmpty()
                )
            }.getOrDefault(ScheduleKind.PRESET),
            customCountdownMinutes = prefs.getInt(KEY_CUSTOM_COUNTDOWN_MINUTES, 2),
            customCountdownSeconds = prefs.getInt(KEY_CUSTOM_COUNTDOWN_SECONDS, 30),
            customExactHour = prefs.getInt(KEY_CUSTOM_EXACT_HOUR, 14),
            customExactMinute = prefs.getInt(KEY_CUSTOM_EXACT_MINUTE, 45),
            customPresets = parseCustomPresets(prefs.getString(KEY_CUSTOM_PRESETS, "").orEmpty()),
            answerAudioMode = loadAnswerAudioMode(application),
            selectedAudioUri = prefs.getString(KEY_AUDIO_URI, "").orEmpty(),
            selectedAudioName = prefs.getString(KEY_AUDIO_NAME, application.getString(R.string.default_audio_name)).orEmpty(),
            timerEndsAtMillis = prefs.getLong(KEY_TIMER_ENDS_AT, 0L),
            callRingTimeoutSeconds = prefs.getInt(KEY_CALL_RING_TIMEOUT_SECONDS, DEFAULT_CALL_RING_TIMEOUT_SECONDS)
                .coerceAtLeast(0),
            alarmRingTimeoutSeconds = prefs.getInt(KEY_ALARM_RING_TIMEOUT_SECONDS, DEFAULT_ALARM_RING_TIMEOUT_SECONDS)
                .coerceAtLeast(0),
            alarmModeItems = initialAlarmModeItems
        )
    )
    val uiState: StateFlow<FakeCallUiState> = _uiState.asStateFlow()

    val delayOptionsSeconds: List<Int> = listOf(0, 10, 30, 60, 120, 300)
    val ringTimeoutOptionsSeconds: List<Int> = listOf(0, 15, 30, 45, 60, 90, 120, 180)

    init {
        _uiState.update { it.copy(callUiMode = CallUIModeSettings.load(application)) }

        // 之前选过的录音可能已经被用户在文件管理器/相册里删掉了。
        // 这里查一次：失效就降级成静音并提示重选——否则接听后只剩没声音，用户不知道为什么。
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            if (state.answerAudioMode == AnswerAudioMode.AUDIO_FILE &&
                state.selectedAudioUri.isNotBlank() &&
                !isAudioUriReadable(state.selectedAudioUri)
            ) {
                prefs.edit().putString(KEY_ANSWER_AUDIO_MODE, AnswerAudioMode.SILENT.name).apply()
                _uiState.update {
                    it.copy(
                        answerAudioMode = AnswerAudioMode.SILENT,
                        statusMessage = str(R.string.status_audio_missing)
                    )
                }
            }

            // 后台触发失败时只发过通知；没给通知权限的机器发不出去，这里兜住。
            val failedAt = CallFailureNotifier.consumePendingFailure(application)
            if (failedAt > 0L) {
                val clock = android.text.format.DateFormat.getTimeFormat(application)
                    .format(java.util.Date(failedAt))
                _uiState.update {
                    it.copy(statusMessage = str(R.string.status_last_call_failed, clock))
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                syncRunningTimerState()
                if (uiState.value.hasRequiredPermissions) {
                    refreshProviderStatus()
                }
                syncAlarmModeState()
                delay(1_000L)
            }
        }

        viewModelScope.launch {
            if (!IS_STORE_EDITION) {
                checkForUpdatesOnStartup()
            }
        }
        ensurePhoneAccountRegistered()
    }

    suspend fun checkForUpdatesManual(): UpdateCheckResult {
        if (IS_STORE_EDITION) return UpdateCheckResult.Unavailable
        return updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
    }

    fun dismissStartupUpdate() {
        _uiState.update { it.copy(startupUpdate = null) }
    }

    fun onPermissionStateChanged(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasRequiredPermissions = granted,
                isProviderEnabled = if (granted) it.isProviderEnabled else false,
                statusMessage = if (granted) it.statusMessage else str(R.string.status_grant_permissions)
            )
        }

        if (granted) {
            ensurePhoneAccountRegistered()
            refreshProviderStatus()
        }
    }

    fun onProviderNameChange(value: String) {
        _uiState.update { it.copy(providerName = value) }
    }

    fun onCallRingTimeoutChange(timeoutSeconds: Int) {
        val normalized = timeoutSeconds.coerceAtLeast(0)
        prefs.edit().putInt(KEY_CALL_RING_TIMEOUT_SECONDS, normalized).apply()
        _uiState.update { it.copy(callRingTimeoutSeconds = normalized) }
    }

    fun onAlarmRingTimeoutChange(timeoutSeconds: Int) {
        val normalized = timeoutSeconds.coerceAtLeast(0)
        prefs.edit().putInt(KEY_ALARM_RING_TIMEOUT_SECONDS, normalized).apply()
        _uiState.update { it.copy(alarmRingTimeoutSeconds = normalized) }
    }

    fun newAlarmModeDraft(): AlarmModeDraft {
        val state = uiState.value
        val now = ZonedDateTime.now().plusMinutes(5)
        return AlarmModeDraft(
            callerName = state.callerName,
            callerNumber = state.callerNumber,
            hour = now.hour,
            minute = now.minute,
            repeatDays = emptySet(),
            oneShotDate = "",
            messageMode = if (state.selectedAudioUri.isBlank()) {
                AlarmMessageMode.APP_VOICE_TTS
            } else {
                AlarmMessageMode.CUSTOM_AUDIO
            },
            ttsMessage = str(R.string.alarm_tts_default_message),
            repeatTtsMessage = false,
            customAudioUri = state.selectedAudioUri,
            customAudioName = state.selectedAudioName,
            snoozeEnabled = true,
            snoozeMinutes = 5,
            speakerDefault = AlarmSpeakerDefault.EARPIECE
        )
    }

    fun draftForAlarm(alarmId: Long): AlarmModeDraft? {
        val alarm = AlarmModeRepository.find(getApplication(), alarmId) ?: return null
        return AlarmModeDraft(
            callerName = alarm.callerName,
            callerNumber = alarm.callerNumber,
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDays = alarm.repeatDays,
            oneShotDate = alarm.oneShotDate,
            messageMode = alarm.messageMode,
            ttsMessage = alarm.ttsMessage.ifBlank { str(R.string.alarm_tts_default_message) },
            repeatTtsMessage = alarm.repeatTtsMessage,
            customAudioUri = alarm.customAudioUri,
            customAudioName = alarm.customAudioName,
            snoozeEnabled = alarm.snoozeEnabled,
            snoozeMinutes = alarm.snoozeMinutes,
            speakerDefault = alarm.speakerDefault
        )
    }

    fun saveAlarmMode(draft: AlarmModeDraft): Boolean {
        val alarmId = System.currentTimeMillis()
        val item = createAlarmModeItem(alarmId, draft) ?: return false
        return persistAlarmModeItem(item, isUpdate = false)
    }

    fun updateAlarmMode(alarmId: Long, draft: AlarmModeDraft): Boolean {
        val existing = AlarmModeRepository.find(getApplication(), alarmId) ?: return false
        val item = createAlarmModeItem(alarmId, draft, enabled = existing.enabled) ?: return false
        return persistAlarmModeItem(item, isUpdate = true)
    }

    fun deleteAlarmMode(alarmId: Long) {
        AlarmModeScheduler.cancel(getApplication(), alarmId)
        val updated = AlarmModeRepository.delete(getApplication(), alarmId)
        _uiState.update {
            it.copy(
                alarmModeItems = updated,
                statusMessage = str(R.string.status_alarm_deleted)
            )
        }
    }

    private fun createAlarmModeItem(
        alarmId: Long,
        draft: AlarmModeDraft,
        enabled: Boolean = true
    ): AlarmModeItem? {
        if (!uiState.value.hasRequiredPermissions) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_grant_permissions_scheduling)) }
            return null
        }
        if (!accountReadyForCurrentMode()) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_enable_calling_accounts)) }
            return null
        }
        val number = draft.callerNumber.trim()
        if (number.isBlank()) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_enter_caller_number_scheduling)) }
            return null
        }
        val callerName = draft.callerName.trim()
        val normalizedDraft = draft.copy(
            callerName = callerName,
            callerNumber = number,
            hour = draft.hour.coerceIn(0, 23),
            minute = draft.minute.coerceIn(0, 59),
            snoozeMinutes = draft.snoozeMinutes.coerceIn(1, 30),
            ttsMessage = draft.ttsMessage.trim(),
            oneShotDate = draft.oneShotDate.trim()
        )
        val oneShot = normalizedDraft.oneShotDate
        return AlarmModeItem(
            id = alarmId,
            callerName = normalizedDraft.callerName,
            callerNumber = normalizedDraft.callerNumber,
            hour = normalizedDraft.hour,
            minute = normalizedDraft.minute,
            // 指定日期与“每周重复”互斥：选了具体某天，就只响那一天。
            repeatDays = if (oneShot.isNotBlank()) {
                emptySet()
            } else {
                normalizedDraft.repeatDays.filter { it in 1..7 }.toSet()
            },
            oneShotDate = oneShot,
            messageMode = normalizedDraft.messageMode,
            ttsMessage = normalizedDraft.ttsMessage,
            repeatTtsMessage = normalizedDraft.repeatTtsMessage,
            customAudioUri = normalizedDraft.customAudioUri,
            customAudioName = normalizedDraft.customAudioName,
            snoozeEnabled = normalizedDraft.snoozeEnabled,
            snoozeMinutes = normalizedDraft.snoozeMinutes,
            speakerDefault = normalizedDraft.speakerDefault,
            enabled = enabled
        )
    }

    private fun persistAlarmModeItem(item: AlarmModeItem, isUpdate: Boolean): Boolean {
        if (!AlarmModeScheduler.canScheduleExact(getApplication())) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_enable_exact_alarms)) }
            return false
        }

        // 已停用的条目只更新数据：不能因为编辑了一个关着的闹钟，就往系统里塞一个
        // 界面显示“已关闭”、到点却会响的调度。
        if (!item.enabled) {
            AlarmModeScheduler.cancel(getApplication(), item.id)
            val updated = AlarmModeRepository.upsert(
                getApplication(),
                item.copy(nextTriggerAtMillis = 0L)
            )
            _uiState.update {
                it.copy(
                    alarmModeItems = updated,
                    statusMessage = str(
                        R.string.status_alarm_saved_for,
                        formatAlarmClockTime(item.hour, item.minute),
                        formatAlarmRepeatDays(getApplication(), item.repeatDays)
                    )
                )
            }
            return true
        }

        // 先纯计算一遍：指定的日期/时间已经过去，在这里就能发现，此时还没碰旧闹钟。
        if (AlarmModeScheduler.computeNextTriggerAtMillis(item) <= 0L) {
            _uiState.update {
                it.copy(
                    statusMessage = str(
                        if (item.oneShotDate.isNotBlank()) {
                            R.string.status_alarm_time_passed
                        } else {
                            R.string.status_alarm_schedule_failed
                        }
                    )
                )
            }
            return false
        }

        // 以下才有副作用。取消与重设之间若失败，必须把原来那份装回去：
        // 否则结果就是“旧的被取消了、新的没设上”，而列表还显示着旧的下次时间。
        AlarmModeScheduler.cancel(getApplication(), item.id)
        val triggerAtMillis = runCatching {
            AlarmModeScheduler.schedule(getApplication(), item)
        }.getOrDefault(0L)
        if (triggerAtMillis <= 0L) {
            restorePreviousSchedule(item.id)
            _uiState.update { it.copy(statusMessage = str(R.string.status_alarm_schedule_failed)) }
            return false
        }
        val persisted = item.copy(nextTriggerAtMillis = triggerAtMillis)
        val updated = AlarmModeRepository.upsert(getApplication(), persisted)
        _uiState.update {
            it.copy(
                alarmModeItems = updated,
                statusMessage = str(
                    if (isUpdate) R.string.status_alarm_updated_for else R.string.status_alarm_saved_for,
                    formatAlarmClockTime(persisted.hour, persisted.minute),
                    formatAlarmRepeatDays(getApplication(), persisted.repeatDays)
                )
            )
        }
        return true
    }

    /** 保存闹钟中途失败时，把改动前的那份调度恢复回去，避免“旧闹钟被取消、新的没建上”。 */
    private fun restorePreviousSchedule(alarmId: Long) {
        val previous = AlarmModeRepository.find(getApplication(), alarmId) ?: return
        if (!previous.enabled) return
        runCatching { AlarmModeScheduler.schedule(getApplication(), previous) }
    }

    fun onAlarmModeEnabledChanged(alarmId: Long, enabled: Boolean) {
        val current = AlarmModeRepository.find(getApplication(), alarmId) ?: return
        if (!enabled) {
            AlarmModeScheduler.cancel(getApplication(), alarmId)
            val updated = AlarmModeRepository.upsert(
                getApplication(),
                current.copy(enabled = false, nextTriggerAtMillis = 0L)
            )
            _uiState.update { it.copy(alarmModeItems = updated) }
            return
        }
        if (!uiState.value.hasRequiredPermissions) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_grant_permissions_scheduling)) }
            return
        }
        if (!accountReadyForCurrentMode()) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_enable_calling_accounts)) }
            return
        }
        if (!AlarmModeScheduler.canScheduleExact(getApplication())) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_enable_exact_alarms)) }
            return
        }
        val enabledItem = current.copy(enabled = true)
        val triggerAtMillis = AlarmModeScheduler.schedule(getApplication(), enabledItem)
        if (triggerAtMillis <= 0L) {
            _uiState.update {
                it.copy(
                    statusMessage = str(
                        if (enabledItem.oneShotDate.isNotBlank()) {
                            R.string.status_alarm_time_passed
                        } else {
                            R.string.status_alarm_schedule_failed
                        }
                    )
                )
            }
            return
        }
        val updated = AlarmModeRepository.upsert(
            getApplication(),
            enabledItem.copy(nextTriggerAtMillis = triggerAtMillis)
        )
        _uiState.update { it.copy(alarmModeItems = updated) }
    }

    fun onCallerNameChange(value: String) {
        _uiState.update { it.copy(callerName = value) }
    }

    fun onCallerNumberChange(value: String) {
        _uiState.update { it.copy(callerNumber = value) }
    }

    fun onPrivateNumberChange(checked: Boolean) {
        prefs.edit().putBoolean(KEY_PRIVATE_NUMBER, checked).apply()
        _uiState.update { it.copy(isPrivateNumber = checked) }
    }

    fun onCallerInputModeChange(mode: CallerInputMode) {
        prefs.edit().putString(KEY_CALLER_INPUT_MODE, mode.name).apply()
        _uiState.update {
            it.copy(
                callerInputMode = mode,
                statusMessage = if (mode == CallerInputMode.CONTACT && it.selectedContact == null) {
                    str(R.string.status_select_contact_scheduling)
                } else {
                    it.statusMessage
                }
            )
        }
    }

    fun onContactPicked(uri: Uri?) {
        if (uri == null) return
        val contact = resolveContactFromUri(uri) ?: run {
            _uiState.update { it.copy(statusMessage = str(R.string.status_contact_pick_failed)) }
            return
        }
        selectContact(contact)
    }

    fun selectContact(contact: CallContact) {
        val state = uiState.value
        val updatedPinned = state.pinnedContacts.map {
            if (sameContact(it, contact)) contact else it
        }
        val updatedRecentBase = buildList {
            var replaced = false
            state.recentContacts.forEach { existing ->
                if (sameContact(existing, contact)) {
                    add(contact)
                    replaced = true
                } else {
                    add(existing)
                }
            }
            if (!replaced) {
                add(contact)
            }
        }.takeLast(MAX_RECENT_CONTACTS)
        val updatedRecent = pruneRecentContacts(
            recentContacts = updatedRecentBase,
            pinnedContacts = updatedPinned
        )

        persistContactState(
            selectedContact = contact,
            pinned = updatedPinned,
            recent = updatedRecent
        )
        _uiState.update {
            it.copy(
                callerInputMode = CallerInputMode.CONTACT,
                selectedContact = contact,
                pinnedContacts = updatedPinned,
                recentContacts = updatedRecent,
                callerName = contact.displayName,
                callerNumber = contact.phoneNumber
            )
        }
    }

    fun togglePinnedContact(contact: CallContact) {
        val state = uiState.value
        val isPinned = state.pinnedContacts.any { sameContact(it, contact) }
        val updatedPinned = if (isPinned) {
            state.pinnedContacts.filterNot { sameContact(it, contact) }
        } else {
            buildList {
                add(contact)
                addAll(state.pinnedContacts.filterNot { sameContact(it, contact) })
            }.take(MAX_PINNED_CONTACTS)
        }
        val updatedRecent = if (isPinned) {
            pruneRecentContacts(
                recentContacts = state.recentContacts,
                pinnedContacts = updatedPinned
            )
        } else {
            val pinnedIndexInRecent = state.recentContacts.indexOfLast { sameContact(it, contact) }
            val trimmedRecent = if (pinnedIndexInRecent >= 0) {
                state.recentContacts.drop(pinnedIndexInRecent + 1)
            } else {
                state.recentContacts
            }
            pruneRecentContacts(
                recentContacts = trimmedRecent,
                pinnedContacts = updatedPinned
            )
        }
        persistContactState(
            selectedContact = state.selectedContact,
            pinned = updatedPinned,
            recent = updatedRecent
        )
        _uiState.update { it.copy(pinnedContacts = updatedPinned, recentContacts = updatedRecent) }
    }

    /**
     * 把联系人从 QCall 的快捷列表里彻底移除（置顶 + 最近都清掉）。
     *
     * 只动 QCall 自己存的这几个联系人快照，手机通讯录一个字节都不碰——用户删的是
     * "这一格快捷方式"，不是"这个人"。如果删的正好是当前选中的那个人，来电人信息
     * 也跟着清空，避免出现"卡片没了但还拿他排来电"的鬼状态。
     */
    fun removeContact(contact: CallContact) {
        val state = uiState.value
        val updatedPinned = state.pinnedContacts.filterNot { sameContact(it, contact) }
        val updatedRecent = state.recentContacts.filterNot { sameContact(it, contact) }
        val wasSelected = state.selectedContact?.let { sameContact(it, contact) } == true
        val newSelected = if (wasSelected) null else state.selectedContact

        persistContactState(
            selectedContact = newSelected,
            pinned = updatedPinned,
            recent = updatedRecent
        )
        _uiState.update {
            it.copy(
                selectedContact = newSelected,
                pinnedContacts = updatedPinned,
                recentContacts = updatedRecent,
                callerName = if (wasSelected) "" else it.callerName,
                callerNumber = if (wasSelected) "" else it.callerNumber
                // 没选人时首页已经有一条红色的"请选择联系人"提示，这里不再重复塞 statusMessage
            )
        }
    }

    fun onDelaySelected(delaySeconds: Int) {
        _uiState.update {
            it.copy(
                selectedDelaySeconds = delaySeconds,
                scheduleKind = ScheduleKind.PRESET
            )
        }
        prefs.edit()
            .putInt(KEY_DELAY_SECONDS, delaySeconds)
            .putString(KEY_SCHEDULE_KIND, ScheduleKind.PRESET.name)
            .apply()
    }

    fun onScheduleKindSelected(kind: ScheduleKind) {
        _uiState.update { it.copy(scheduleKind = kind) }
        prefs.edit().putString(KEY_SCHEDULE_KIND, kind.name).apply()
    }

    fun onCustomCountdownChange(minutes: Int, seconds: Int) {
        val normalizedMinutes = minutes.coerceIn(0, 59)
        val normalizedSeconds = seconds.coerceIn(0, 59)
        _uiState.update {
            it.copy(
                customCountdownMinutes = normalizedMinutes,
                customCountdownSeconds = normalizedSeconds
            )
        }
        prefs.edit()
            .putInt(KEY_CUSTOM_COUNTDOWN_MINUTES, normalizedMinutes)
            .putInt(KEY_CUSTOM_COUNTDOWN_SECONDS, normalizedSeconds)
            .apply()
    }

    fun onCustomExactTimeChange(hour: Int, minute: Int) {
        val normalizedHour = hour.coerceIn(0, 23)
        val normalizedMinute = minute.coerceIn(0, 59)
        _uiState.update {
            it.copy(
                customExactHour = normalizedHour,
                customExactMinute = normalizedMinute
            )
        }
        prefs.edit()
            .putInt(KEY_CUSTOM_EXACT_HOUR, normalizedHour)
            .putInt(KEY_CUSTOM_EXACT_MINUTE, normalizedMinute)
            .apply()
    }

    fun addCustomPreset(kind: ScheduleKind) {
        val state = uiState.value
        val preset = when (kind) {
            ScheduleKind.CUSTOM_COUNTDOWN -> {
                val minutes = state.customCountdownMinutes.coerceIn(0, 59)
                val seconds = state.customCountdownSeconds.coerceIn(0, 59)
                CustomPreset(kind = kind, minutes = minutes, seconds = seconds)
            }
            ScheduleKind.CUSTOM_EXACT -> {
                val hour = state.customExactHour.coerceIn(0, 23)
                val minute = state.customExactMinute.coerceIn(0, 59)
                CustomPreset(kind = kind, hour = hour, minute = minute)
            }
            ScheduleKind.PRESET -> return
        }

        val existing = state.customPresets.toMutableList()
        if (existing.any { it == preset }) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_preset_already_saved)) }
            return
        }
        existing.add(0, preset)

        prefs.edit()
            .putString(KEY_CUSTOM_PRESETS, serializeCustomPresets(existing))
            .apply()

        _uiState.update {
            it.copy(
                customPresets = existing,
                statusMessage = str(R.string.status_custom_preset_saved)
            )
        }
    }

    fun onCustomPresetSelected(preset: CustomPreset) {
        when (preset.kind) {
            ScheduleKind.CUSTOM_COUNTDOWN -> {
                onCustomCountdownChange(preset.minutes, preset.seconds)
                onScheduleKindSelected(ScheduleKind.CUSTOM_COUNTDOWN)
            }
            ScheduleKind.CUSTOM_EXACT -> {
                onCustomExactTimeChange(preset.hour, preset.minute)
                onScheduleKindSelected(ScheduleKind.CUSTOM_EXACT)
            }
            else -> Unit
        }
    }

    fun removeCustomPreset(preset: CustomPreset) {
        val updated = uiState.value.customPresets.filterNot { it == preset }
        prefs.edit()
            .putString(KEY_CUSTOM_PRESETS, serializeCustomPresets(updated))
            .apply()
        _uiState.update {
            it.copy(
                customPresets = updated,
                statusMessage = str(R.string.status_preset_removed)
            )
        }
    }

    fun onAudioFileSelected(uri: Uri?) {
        if (uri == null) {
            return
        }

        // 选中的文件必须先能真的打开：有的文档提供方返回的 URI 出了选择器就失效，
        // 存下去只会变成“接通后没声音、用户不知道为什么”。
        if (!isAudioUriReadable(uri.toString())) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_audio_missing)) }
            return
        }

        val app = getApplication<Application>()
        val resolver = app.contentResolver

        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val displayName = resolveDisplayName(uri)

        prefs.edit()
            .putString(KEY_AUDIO_URI, uri.toString())
            .putString(KEY_AUDIO_NAME, displayName)
            .putString(KEY_ANSWER_AUDIO_MODE, AnswerAudioMode.AUDIO_FILE.name)
            .apply()

        _uiState.update {
            it.copy(
                answerAudioMode = AnswerAudioMode.AUDIO_FILE,
                selectedAudioUri = uri.toString(),
                selectedAudioName = displayName,
                statusMessage = str(R.string.status_audio_selected, displayName)
            )
        }
    }

    fun clearAudioSelection() {
        val nextMode = if (uiState.value.answerAudioMode == AnswerAudioMode.AUDIO_FILE) {
            AnswerAudioMode.SILENT
        } else {
            uiState.value.answerAudioMode
        }
        prefs.edit()
            .remove(KEY_AUDIO_URI)
            .putString(KEY_AUDIO_NAME, str(R.string.default_audio_name))
            .putString(KEY_ANSWER_AUDIO_MODE, nextMode.name)
            .apply()

        _uiState.update {
            it.copy(
                answerAudioMode = nextMode,
                selectedAudioUri = "",
                selectedAudioName = str(R.string.default_audio_name),
                statusMessage = str(R.string.status_audio_disabled)
            )
        }
    }

    fun onAnswerAudioModeChange(mode: AnswerAudioMode) {
        val state = uiState.value
        if (mode == AnswerAudioMode.AUDIO_FILE && state.selectedAudioUri.isBlank()) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_select_audio_file_first)) }
            return
        }
        prefs.edit()
            .putString(KEY_ANSWER_AUDIO_MODE, mode.name)
            .apply()

        _uiState.update {
            it.copy(
                answerAudioMode = mode,
                statusMessage = str(
                    when (mode) {
                        AnswerAudioMode.SILENT -> R.string.status_answer_audio_silent
                        AnswerAudioMode.AUDIO_FILE -> R.string.status_answer_audio_file
                    }
                )
            )
        }
    }

    fun saveProvider() {
        if (!uiState.value.hasRequiredPermissions) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_grant_permissions_first)) }
            return
        }

        val providerName = uiState.value.providerName.trim().ifBlank { str(R.string.default_provider_name) }
        val registered = telecomHelper.registerOrUpdatePhoneAccount(providerName)

        prefs.edit().putString(KEY_PROVIDER_NAME, providerName).apply()

        _uiState.update {
            it.copy(
                providerName = providerName,
                statusMessage = if (registered) {
                    str(R.string.status_provider_saved)
                } else {
                    str(R.string.status_provider_register_failed)
                }
            )
        }

        refreshProviderStatus()
    }

    fun loadSimProviderOptions(): List<SimProviderOption> {
        val context = getApplication<Application>()
        val hasPermission =
            context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                    PackageManager.PERMISSION_GRANTED ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            context.checkSelfPermission(Manifest.permission.READ_PHONE_NUMBERS) ==
                            PackageManager.PERMISSION_GRANTED)

        if (!hasPermission) return emptyList()

        val subscriptionManager = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
        return runCatching {
            subscriptionManager.activeSubscriptionInfoList.orEmpty()
                .mapNotNull { info ->
                    val simOperatorName = runCatching {
                        val subscriptionTelephony = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            telephonyManager?.createForSubscriptionId(info.subscriptionId)
                        } else {
                            telephonyManager
                        }
                        subscriptionTelephony
                            ?.simOperatorName
                            .orEmpty()
                            .trim()
                    }.getOrDefault("")
                    val displayName = info.displayName?.toString().orEmpty().trim()
                    val carrierName = info.carrierName?.toString().orEmpty().trim()
                    val providerName = listOf(
                        simOperatorName,
                        displayName,
                        carrierName
                    ).firstOrNull { candidate ->
                        candidate.isStableSimProviderName()
                    }.orEmpty()
                    if (providerName.isBlank()) return@mapNotNull null
                    SimProviderOption(
                        subscriptionId = info.subscriptionId,
                        displayName = providerName,
                        carrierName = carrierName.takeIf { it.isStableSimProviderName() }.orEmpty(),
                        slotIndex = info.simSlotIndex
                    )
                }
                .distinctBy { option -> option.subscriptionId }
        }.getOrDefault(emptyList())
    }

    fun applySimProviderName(option: SimProviderOption) {
        val providerName = option.displayName.trim()
            .ifBlank { option.carrierName.trim() }
            .ifBlank { str(R.string.default_provider_name) }
        val registered = if (uiState.value.hasRequiredPermissions) {
            telecomHelper.registerOrUpdatePhoneAccount(providerName)
        } else {
            false
        }

        prefs.edit().putString(KEY_PROVIDER_NAME, providerName).apply()
        _uiState.update {
            it.copy(
                providerName = providerName,
                statusMessage = when {
                    !uiState.value.hasRequiredPermissions -> str(R.string.status_grant_permissions_first)
                    registered -> str(R.string.status_provider_saved)
                    else -> str(R.string.status_provider_register_failed)
                }
            )
        }
        refreshProviderStatus()
    }

    fun openCallingAccountsIntent(): Intent {
        return Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, true).apply()
        _uiState.update { it.copy(isOnboardingComplete = true) }
    }

    fun canScheduleExactAlarms(): Boolean {
        return FakeCallAlarmScheduler.canScheduleExact(getApplication())
    }

    fun openExactAlarmSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${getApplication<Application>().packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent()
        }
    }

    fun onTriggerOrCancelClicked() {
        if (uiState.value.isTimerRunning) {
            cancelTimer()
        } else {
            scheduleFakeCall()
        }
    }

    private fun scheduleFakeCall() {
        val state = uiState.value
        if (!state.hasRequiredPermissions) {
            _uiState.update { it.copy(statusMessage = str(R.string.status_grant_permissions_scheduling)) }
            return
        }
        if (!accountReadyForCurrentMode()) {
            _uiState.update {
                it.copy(statusMessage = str(R.string.status_enable_calling_accounts))
            }
            return
        }

        val (resolvedName, resolvedNumber) = resolveCaller(state)
        val number = resolvedNumber.trim()
        if (number.isBlank() && !state.isPrivateNumber) {
            _uiState.update {
                it.copy(
                    statusMessage = if (state.callerInputMode == CallerInputMode.CONTACT) {
                        str(R.string.status_select_contact_scheduling)
                    } else {
                        str(R.string.status_enter_caller_number_scheduling)
                    }
                )
            }
            return
        }

        prefs.edit()
            .putString(KEY_CALLER_NAME, if (state.isPrivateNumber) "" else resolvedName)
            .putString(KEY_CALLER_NUMBER, if (state.isPrivateNumber) "" else number)
            .apply()

        val now = System.currentTimeMillis()
        val selectedDelaySeconds = when (state.scheduleKind) {
            ScheduleKind.PRESET -> state.selectedDelaySeconds
            ScheduleKind.CUSTOM_COUNTDOWN -> customCountdownSeconds(state)
            ScheduleKind.CUSTOM_EXACT -> 0
        }

        val triggerAtMillis = when (state.scheduleKind) {
            ScheduleKind.CUSTOM_EXACT -> computeNextExactTriggerMillis(
                state.customExactHour,
                state.customExactMinute
            )
            else -> now + selectedDelaySeconds * 1_000L
        }

        if (triggerAtMillis <= now + 1_000L) {
            val triggered = CallTriggerRouter.trigger(
                context = getApplication(),
                callerName = resolvedName,
                callerNumber = number,
                providerName = state.providerName
            )

            prefs.edit().remove(KEY_TIMER_ENDS_AT).apply()
            _uiState.update {
                it.copy(
                    isTimerRunning = false,
                    timerEndsAtMillis = 0L,
                    statusMessage = if (triggered) {
                        str(R.string.status_triggering_now)
                    } else {
                        str(R.string.status_trigger_failed)
                    }
                )
            }
            return
        }

        if (selectedDelaySeconds > 0 &&
            selectedDelaySeconds <= FakeCallSchedulerService.MAX_SHORT_DELAY_SECONDS
        ) {
            // Short delays must not go through AlarmManager: the system rate-limits exact alarms.
            FakeCallAlarmScheduler.cancel(getApplication())
            val started = FakeCallSchedulerService.start(
                context = getApplication(),
                delaySeconds = selectedDelaySeconds,
                callerName = resolvedName,
                callerNumber = number,
                providerName = state.providerName
            )
            if (!started) {
                _uiState.update { it.copy(statusMessage = str(R.string.status_trigger_failed)) }
                return
            }
            prefs.edit()
                .putLong(KEY_TIMER_ENDS_AT, triggerAtMillis)
                .apply()
            _uiState.update {
                it.copy(
                    isTimerRunning = true,
                    timerEndsAtMillis = triggerAtMillis,
                    statusMessage = buildScheduleStatus(state.scheduleKind, selectedDelaySeconds, triggerAtMillis)
                )
            }
            return
        }

        FakeCallAlarmScheduler.cancel(getApplication())
        val scheduled = FakeCallAlarmScheduler.scheduleExact(
            context = getApplication(),
            triggerAtMillis = triggerAtMillis,
            callerName = resolvedName,
            callerNumber = number,
            providerName = state.providerName
        )

        if (!scheduled) {
            _uiState.update {
                it.copy(statusMessage = str(R.string.status_enable_exact_alarms))
            }
            return
        }

        prefs.edit()
            .putLong(KEY_TIMER_ENDS_AT, triggerAtMillis)
            .apply()
        _uiState.update {
            it.copy(
                isTimerRunning = true,
                timerEndsAtMillis = triggerAtMillis,
                statusMessage = buildScheduleStatus(state.scheduleKind, selectedDelaySeconds, triggerAtMillis)
            )
        }
    }

    private fun cancelTimer() {
        FakeCallAlarmScheduler.cancel(getApplication())
        FakeCallSchedulerService.cancel(getApplication())
        prefs.edit()
            .remove(KEY_TIMER_ENDS_AT)
            .apply()
        _uiState.update {
            it.copy(
                isTimerRunning = false,
                timerEndsAtMillis = 0L,
                statusMessage = str(R.string.status_timer_cancelled)
            )
        }
    }

    private fun syncRunningTimerState() {
        val endsAt = prefs.getLong(KEY_TIMER_ENDS_AT, 0L)
        if (endsAt <= 0L) {
            if (uiState.value.isTimerRunning || uiState.value.timerEndsAtMillis != 0L) {
                _uiState.update { it.copy(isTimerRunning = false, timerEndsAtMillis = 0L) }
            }
            return
        }

        val now = System.currentTimeMillis()
        if (now >= endsAt) {
            FakeCallAlarmScheduler.cancel(getApplication())
            FakeCallSchedulerService.cancel(getApplication())
            prefs.edit().remove(KEY_TIMER_ENDS_AT).apply()

            // A scheduled call can be missed if the process was killed or an alarm was
            // delayed by the system. Fire a recently missed call instead of dropping it silently.
            var status: String? = null
            if (now - endsAt <= MISSED_CALL_RETRY_WINDOW_MS) {
                val app = getApplication<Application>()
                val name = prefs.getString(KEY_CALLER_NAME, "").orEmpty()
                val number = prefs.getString(KEY_CALLER_NUMBER, "").orEmpty()
                val provider = prefs.getString(
                    KEY_PROVIDER_NAME,
                    app.getString(R.string.default_provider_name)
                ).orEmpty()
                val triggered = CallTriggerRouter.trigger(
                    context = app,
                    callerName = name,
                    callerNumber = number,
                    providerName = provider.ifBlank { app.getString(R.string.default_provider_name) }
                )
                status = str(
                    if (triggered) R.string.status_triggering_now else R.string.status_trigger_failed
                )
            }
            _uiState.update {
                it.copy(
                    isTimerRunning = false,
                    timerEndsAtMillis = 0L,
                    statusMessage = status ?: it.statusMessage
                )
            }
        } else {
            if (!uiState.value.isTimerRunning || uiState.value.timerEndsAtMillis != endsAt) {
                _uiState.update {
                    it.copy(isTimerRunning = true, timerEndsAtMillis = endsAt)
                }
            }
        }
    }

    private fun syncAlarmModeState() {
        val now = System.currentTimeMillis()
        var changed = false
        val updated = AlarmModeRepository.load(getApplication()).map { alarm ->
            if (!alarm.enabled) {
                if (alarm.nextTriggerAtMillis != 0L) {
                    changed = true
                    alarm.copy(nextTriggerAtMillis = 0L)
                } else {
                    alarm
                }
            } else if (alarm.nextTriggerAtMillis <= now + 1_000L) {
                val next = AlarmModeScheduler.computeNextTriggerAtMillis(alarm)
                when {
                    next > 0L && next != alarm.nextTriggerAtMillis -> {
                        changed = true
                        alarm.copy(nextTriggerAtMillis = next)
                    }
                    // 指定日期的一次性闹钟错过了（关机、系统丢了广播）就收尾：
                    // 否则列表会一直挂着“下次响铃 昨天 08:00”。
                    next <= 0L && alarm.repeatDays.isEmpty() -> {
                        changed = true
                        alarm.copy(enabled = false, nextTriggerAtMillis = 0L)
                    }
                    else -> alarm
                }
            } else {
                alarm
            }
        }
        if (changed) {
            AlarmModeRepository.replaceAll(getApplication(), updated)
        }
        if (uiState.value.alarmModeItems != updated) {
            _uiState.update { it.copy(alarmModeItems = updated) }
        }
    }

    private fun ensurePhoneAccountRegistered() {
        val label = uiState.value.providerName.ifBlank { str(R.string.default_provider_name) }
        telecomHelper.registerOrUpdatePhoneAccount(label)
    }

    /**
     * 切换来电显示方式。必须同步更新 UiState：引导页、设置页切完都是回到同一个界面的另一屏，
     * 不会触发 Activity 的 ON_RESUME，光写 prefs 的话主界面还按旧模式判断。
     */
    fun applyCallUiMode(mode: CallUIMode) {
        CallUIModeSettings.save(getApplication(), mode)
        _uiState.update { it.copy(callUiMode = mode) }
        if (mode == CallUIMode.SYSTEM) {
            // 系统"通话账户"页只列出已注册的账户。没注册过的话，用户被带到那一页会发现
            // 根本没有 QCall 这一项，也就无从启用——这本身就是"系统界面不生效"的一种。
            ensurePhoneAccountRegistered()
            refreshProviderStatus()
        }
    }

    /**
     * 当前模式是否已经具备发起来电的条件。
     * 系统界面要求系统里启用了通话账户；应用内界面不注册账户，账户状态与它无关。
     * 下面三处调度入口以前一律硬判 isProviderEnabled，等于把应用内模式的用户也卡住了。
     */
    private fun accountReadyForCurrentMode(): Boolean =
        CallUIModeSettings.load(getApplication()) == CallUIMode.IN_APP ||
            uiState.value.isProviderEnabled

    /**
     * 应用回到前台时调用（从系统设置、权限页返回也一样）。
     * 用户可能刚在系统里启用了通话账户或关了电池优化，界面上的状态必须跟着变，
     * 不能停在上一次进入页面时的旧值。
     */
    fun refreshSystemState() {
        val mode = CallUIModeSettings.load(getApplication())
        _uiState.update { it.copy(callUiMode = mode) }
        refreshProviderStatus()
    }

    private fun refreshProviderStatus() {
        if (!uiState.value.hasRequiredPermissions) {
            _uiState.update { it.copy(isProviderEnabled = false) }
            return
        }
        val enabled = telecomHelper.isAccountEnabled()
        _uiState.update { it.copy(isProviderEnabled = enabled) }
    }

    private suspend fun checkForUpdatesOnStartup() {
        when (val result = updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)) {
            is UpdateCheckResult.UpdateAvailable -> {
                _uiState.update { it.copy(startupUpdate = result.release) }
            }
            else -> Unit
        }
    }

    private fun customCountdownSeconds(state: FakeCallUiState): Int {
        val minutes = state.customCountdownMinutes.coerceAtLeast(0)
        val seconds = state.customCountdownSeconds.coerceAtLeast(0)
        return minutes * 60 + seconds
    }

    /** 这个 URI 现在还能读吗（文件被删、授权失效都算不能读）。 */
    private fun isAudioUriReadable(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return runCatching {
            getApplication<Application>().contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun loadAnswerAudioMode(context: Context): AnswerAudioMode {
        val selectedAudioUri = prefs.getString(KEY_AUDIO_URI, "").orEmpty()
        val storedMode = prefs.getString(KEY_ANSWER_AUDIO_MODE, "").orEmpty()
        // 旧版本可能存过已移除的模式名：valueOf 失败就按"有没有选过音频"回退
        val parsedMode = runCatching { AnswerAudioMode.valueOf(storedMode) }.getOrNull()
        val legacyMode = parsedMode ?: when {
            selectedAudioUri.isNotBlank() -> AnswerAudioMode.AUDIO_FILE
            else -> AnswerAudioMode.SILENT
        }

        val normalized = when (legacyMode) {
            AnswerAudioMode.AUDIO_FILE -> if (selectedAudioUri.isNotBlank()) legacyMode else AnswerAudioMode.SILENT
            else -> legacyMode
        }

        prefs.edit()
            .putString(KEY_ANSWER_AUDIO_MODE, normalized.name)
            .apply()

        return normalized
    }

    private fun resolveCaller(state: FakeCallUiState): Pair<String, String> {
        if (state.isPrivateNumber) return "" to ""
        return if (state.callerInputMode == CallerInputMode.CONTACT) {
            val contact = state.selectedContact
            if (contact != null) {
                contact.displayName to contact.phoneNumber
            } else {
                "" to ""
            }
        } else {
            state.callerName to state.callerNumber
        }
    }

    private fun computeNextExactTriggerMillis(hour: Int, minute: Int): Long {
        val now = ZonedDateTime.now()
        var target = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    private fun buildScheduleStatus(
        kind: ScheduleKind,
        delaySeconds: Int,
        triggerAtMillis: Long
    ): String {
        return when (kind) {
            ScheduleKind.CUSTOM_EXACT -> {
                val time = Instant.ofEpochMilli(triggerAtMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalTime()
                val locale = currentLocale()
                val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                    .withLocale(locale)
                str(R.string.status_call_scheduled_for, time.format(formatter))
            }
            else -> str(
                R.string.status_timer_started_for,
                DelayFormatter.formatLong(getApplication(), delaySeconds)
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun currentLocale(): Locale {
        val configuration = getApplication<Application>().resources.configuration
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.locales[0] ?: Locale.getDefault()
        } else {
            configuration.locale ?: Locale.getDefault()
        }
    }

    private fun formatAlarmClockTime(hour: Int, minute: Int): String {
        val locale = currentLocale()
        val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
        return ZonedDateTime.now()
            .withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
            .toLocalTime()
            .format(formatter)
    }

    private fun formatAlarmRepeatDays(context: Context, days: Set<Int>): String {
        if (days.isEmpty()) return str(R.string.alarm_repeat_once)
        return days.sorted().joinToString(", ") { day ->
            AlarmModeScheduler.dayLabel(context, day)
        }
    }

    private fun parseCustomPresets(raw: String): List<CustomPreset> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.isEmpty()) return@mapNotNull null
            return@mapNotNull when (parts[0]) {
                "C" -> {
                    if (parts.size < 3) return@mapNotNull null
                    val minutes = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val seconds = parts[2].toIntOrNull() ?: return@mapNotNull null
                    CustomPreset(
                        kind = ScheduleKind.CUSTOM_COUNTDOWN,
                        minutes = minutes.coerceIn(0, 59),
                        seconds = seconds.coerceIn(0, 59)
                    )
                }
                "E" -> {
                    if (parts.size < 3) return@mapNotNull null
                    val hour = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val minute = parts[2].toIntOrNull() ?: return@mapNotNull null
                    CustomPreset(
                        kind = ScheduleKind.CUSTOM_EXACT,
                        hour = hour.coerceIn(0, 23),
                        minute = minute.coerceIn(0, 59)
                    )
                }
                else -> null
            }
        }
    }

    private fun serializeCustomPresets(presets: List<CustomPreset>): String {
        return presets.joinToString("|") { preset ->
            when (preset.kind) {
                ScheduleKind.CUSTOM_COUNTDOWN -> "C,${preset.minutes},${preset.seconds}"
                ScheduleKind.CUSTOM_EXACT -> "E,${preset.hour},${preset.minute}"
                else -> ""
            }
        }.trim('|')
    }

    private fun fallbackNameFromUri(uri: Uri): String {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(getApplication(), uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        }.getOrNull().orEmpty().ifBlank {
            uri.lastPathSegment ?: str(R.string.default_selected_audio)
        }.also {
            runCatching { retriever.release() }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val displayName = runCatching {
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
        }.getOrNull()
        return displayName ?: fallbackNameFromUri(uri)
    }

    private fun resolveContactFromUri(uri: Uri): CallContact? {
        val resolver = getApplication<Application>().contentResolver
        val phoneProjection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )

        runCatching {
            resolver.query(uri, phoneProjection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val idIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val thumbIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                val photoIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                val contactId = if (idIndex >= 0) cursor.getLong(idIndex) else 0L
                val lookupKey = if (lookupIndex >= 0) cursor.getString(lookupIndex).orEmpty() else ""
                val number = if (numberIndex >= 0) cursor.getString(numberIndex).orEmpty().trim() else ""
                if (number.isBlank()) return@use null
                val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                val thumbnailUri = if (thumbIndex >= 0) cursor.getString(thumbIndex).orEmpty() else ""
                val photoUri = if (photoIndex >= 0) cursor.getString(photoIndex).orEmpty() else ""
                val resolvedPhotoUri = thumbnailUri.ifBlank { photoUri }
                val avatarBase64 = encodeContactAvatarBase64(
                    contactId = contactId,
                    lookupKey = lookupKey,
                    photoUri = resolvedPhotoUri
                )

                return CallContact(
                    id = contactId,
                    displayName = name.ifBlank { number },
                    phoneNumber = number,
                    photoUri = resolvedPhotoUri,
                    avatarBase64 = avatarBase64
                )
            }
        }

        val contactProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.PHOTO_URI
        )
        var id = 0L
        var name = ""
        var photoUri = ""
        runCatching {
            resolver.query(uri, contactProjection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameIndex = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    val photoIndex = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
                    if (idIndex >= 0) id = cursor.getLong(idIndex)
                    if (nameIndex >= 0) name = cursor.getString(nameIndex).orEmpty()
                    if (photoIndex >= 0) photoUri = cursor.getString(photoIndex).orEmpty()
                }
            }
        }
        if (id <= 0L) return null
        val number = resolvePrimaryNumberForContact(id).trim()
        if (number.isBlank()) return null
        return CallContact(
            id = id,
            displayName = name.ifBlank { number },
            phoneNumber = number,
            photoUri = photoUri,
            avatarBase64 = encodeContactAvatarBase64(contactId = id, lookupKey = "", photoUri = photoUri)
        )
    }

    private fun encodeContactAvatarBase64(
        contactId: Long,
        lookupKey: String,
        photoUri: String
    ): String {
        val resolver = getApplication<Application>().contentResolver

        fun decodeFromUri(uriString: String): Bitmap? {
            if (uriString.isBlank()) return null
            return runCatching {
                resolver.openInputStream(Uri.parse(uriString))?.use(BitmapFactory::decodeStream)
            }.getOrNull()
        }

        val directPhoto = decodeFromUri(photoUri)
        val lookupPhoto = if (directPhoto == null && contactId > 0L) {
            val lookupUri = if (lookupKey.isNotBlank()) {
                ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
            } else {
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            }
            runCatching {
                ContactsContract.Contacts.openContactPhotoInputStream(resolver, lookupUri, true)
                    ?.use(BitmapFactory::decodeStream)
            }.getOrNull()
        } else {
            null
        }

        val bitmap = directPhoto ?: lookupPhoto ?: return ""
        return bitmapToBase64(bitmap)
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
        val bytes = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }

    private fun resolvePrimaryNumberForContact(contactId: Long): String {
        val resolver = getApplication<Application>().contentResolver
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?"
        val args = arrayOf(contactId.toString())
        return runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (index >= 0) cursor.getString(index).orEmpty() else ""
                } else {
                    ""
                }
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun String.isStableSimProviderName(): Boolean {
        val value = trim()
        if (value.isBlank()) return false
        val compact = value
            .lowercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }
        return compact !in UNSTABLE_SIM_PROVIDER_NAMES
    }

    private fun persistContactState(
        selectedContact: CallContact?,
        pinned: List<CallContact>,
        recent: List<CallContact>
    ) {
        prefs.edit()
            .putString(KEY_SELECTED_CONTACT, serializeContact(selectedContact))
            .putString(KEY_PINNED_CONTACTS, serializeContactList(pinned))
            .putString(KEY_RECENT_CONTACTS, serializeContactList(recent))
            .apply()
    }

    private fun pruneRecentContacts(
        recentContacts: List<CallContact>,
        pinnedContacts: List<CallContact>
    ): List<CallContact> {
        val limit = if (pinnedContacts.isNotEmpty()) 1 else 3
        val deduped = buildList {
            recentContacts.forEach { contact ->
                if (none { existing -> sameContact(existing, contact) }) {
                    add(contact)
                }
            }
        }
        return deduped
            .filterNot { recent -> pinnedContacts.any { sameContact(it, recent) } }
            .takeLast(limit)
    }

    private fun sameContact(a: CallContact, b: CallContact): Boolean {
        return if (a.id > 0 && b.id > 0) a.id == b.id else a.phoneNumber == b.phoneNumber
    }

    private fun serializeContact(contact: CallContact?): String {
        if (contact == null) return ""
        return JSONObject().apply {
            put("id", contact.id)
            put("name", contact.displayName)
            put("number", contact.phoneNumber)
            put("photoUri", contact.photoUri)
            put("avatarBase64", contact.avatarBase64)
        }.toString()
    }

    private fun parseContact(raw: String): CallContact? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val number = obj.optString("number").orEmpty()
            if (number.isBlank()) return@runCatching null
            CallContact(
                id = obj.optLong("id", 0L),
                displayName = obj.optString("name").orEmpty().ifBlank { number },
                phoneNumber = number,
                photoUri = obj.optString("photoUri").orEmpty(),
                avatarBase64 = obj.optString("avatarBase64").orEmpty()
            )
        }.getOrNull()
    }

    private fun serializeContactList(contacts: List<CallContact>): String {
        return JSONArray().apply {
            contacts.forEach { contact ->
                put(
                    JSONObject().apply {
                        put("id", contact.id)
                        put("name", contact.displayName)
                        put("number", contact.phoneNumber)
                        put("photoUri", contact.photoUri)
                        put("avatarBase64", contact.avatarBase64)
                    }
                )
            }
        }.toString()
    }

    private fun parseContactList(raw: String): List<CallContact> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val number = obj.optString("number").orEmpty().trim()
                    if (number.isBlank()) continue
                    add(
                        CallContact(
                            id = obj.optLong("id", 0L),
                            displayName = obj.optString("name").orEmpty().ifBlank { number },
                            phoneNumber = number,
                            photoUri = obj.optString("photoUri").orEmpty(),
                            avatarBase64 = obj.optString("avatarBase64").orEmpty()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "fake_call_prefs"
        private const val KEY_PROVIDER_NAME = "provider_name"
        private const val KEY_CALLER_NAME = "caller_name"
        private const val KEY_CALLER_NUMBER = "caller_number"
        private const val KEY_PRIVATE_NUMBER = "private_number"
        private const val KEY_CALLER_INPUT_MODE = "caller_input_mode"
        private const val KEY_SELECTED_CONTACT = "selected_contact"
        private const val KEY_PINNED_CONTACTS = "pinned_contacts"
        private const val KEY_RECENT_CONTACTS = "recent_contacts"
        private const val KEY_DELAY_SECONDS = "delay_seconds"
        private const val KEY_SCHEDULE_KIND = "schedule_kind"
        private const val KEY_CUSTOM_COUNTDOWN_MINUTES = "custom_countdown_minutes"
        private const val KEY_CUSTOM_COUNTDOWN_SECONDS = "custom_countdown_seconds"
        private const val KEY_CUSTOM_EXACT_HOUR = "custom_exact_hour"
        private const val KEY_CUSTOM_EXACT_MINUTE = "custom_exact_minute"
        private const val KEY_CUSTOM_PRESETS = "custom_presets"
        private const val KEY_TIMER_ENDS_AT = "timer_ends_at"
        private const val KEY_ANSWER_AUDIO_MODE = "answer_audio_mode"
        private const val KEY_AUDIO_URI = "audio_uri"
        private const val KEY_AUDIO_NAME = "audio_name"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_CALL_RING_TIMEOUT_SECONDS = "call_ring_timeout_seconds"
        private const val KEY_ALARM_RING_TIMEOUT_SECONDS = "alarm_ring_timeout_seconds"
        private const val DEFAULT_CALL_RING_TIMEOUT_SECONDS = 45
        private const val DEFAULT_ALARM_RING_TIMEOUT_SECONDS = 0
        private const val MISSED_CALL_RETRY_WINDOW_MS = 5 * 60 * 1_000L
        private const val MAX_RECENT_CONTACTS = 12
        private const val MAX_PINNED_CONTACTS = 8
        private val UNSTABLE_SIM_PROVIDER_NAMES = setOf(
            "wifi",
            "wificalling",
            "wlan",
            "wlancalling",
            "vowifi"
        )

        fun formatDelay(context: Context, seconds: Int): String {
            return DelayFormatter.formatLong(context, seconds)
        }

        fun formatRingTimeout(context: Context, seconds: Int): String {
            val safeSeconds = seconds.coerceAtLeast(0)
            if (safeSeconds == 0) {
                return context.getString(R.string.settings_ring_timeout_unlimited)
            }
            return DelayFormatter.formatLong(context, safeSeconds)
        }
    }
}

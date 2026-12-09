package com.upnp.fakeCall

import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

class FakeCallConnectionService : ConnectionService() {

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle,
        request: ConnectionRequest
    ): Connection {
        val extras = request.extras?.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS)
        // Prefer the original number from extras: a private call uses a routing placeholder
        // in the address but must keep an empty number so it shows as "restricted".
        val number = extras?.getString(TelecomHelper.EXTRA_FAKE_CALLER_NUMBER)?.trim()
            ?: request.address?.schemeSpecificPart
            ?: getString(R.string.notification_unknown_caller)
        val name = extras?.getString(TelecomHelper.EXTRA_FAKE_CALLER_NAME).orEmpty()
        val source = IncomingCallSource.fromStorage(
            extras?.getString(TelecomHelper.EXTRA_FAKE_CALL_SOURCE)
        )
        val defaultRingTimeoutSeconds = if (source == IncomingCallSource.ALARM) 0 else 45
        val ringTimeoutSeconds = extras?.getInt(TelecomHelper.EXTRA_RING_TIMEOUT_SECONDS, defaultRingTimeoutSeconds)
            ?: defaultRingTimeoutSeconds

        return FakeConnection(
            context = this,
            callerName = name,
            callerNumber = number,
            ringTimeoutSeconds = ringTimeoutSeconds
        )
    }
}

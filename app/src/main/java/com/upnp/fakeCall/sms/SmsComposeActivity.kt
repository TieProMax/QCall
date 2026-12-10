package com.upnp.fakeCall.sms

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upnp.fakeCall.AppLocale
import com.upnp.fakeCall.MainActivity
import com.upnp.fakeCall.R
import com.upnp.fakeCall.ui.theme.FakecallTheme

/**
 * 处理 ACTION_SENDTO（sms:/smsto:/mms:/mmsto:）。
 *
 * 两个作用：
 * 1. 让系统认为 QCall 是一个"能处理发短信请求"的应用——这是被列为默认短信应用候选的
 *    必要条件之一，缺了它系统选择器里根本看不到 QCall。
 * 2. 当用户从通讯录点"发短信"掉进来时，明确告诉他这里不会发真实短信，别让他在不知情
 *    的情况下以为已经发出去了。
 *
 * 这里刻意不做发送界面：QCall 不是真实短信应用，一进来就只给"去创建模拟短信"的入口。
 */
class SmsComposeActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // sms:+8613800138000?body=xxx 这种带查询参数的写法很常见，号码要截掉 ?
        val address = intent?.data?.schemeSpecificPart
            ?.substringBefore("?")
            ?.trim()
            .orEmpty()
        setContent {
            FakecallTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    BlockedComposeScreen(
                        address = address,
                        onCreateVirtual = {
                            val open = Intent(this, MainActivity::class.java).apply {
                                action = MainActivity.ACTION_OPEN_SMS
                                putExtra(MainActivity.EXTRA_SMS_ADDRESS, address)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            startActivity(open)
                            finish()
                        },
                        onRestore = {
                            SmsRestoreLauncher.launch(this)
                            finish()
                        },
                        onClose = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedComposeScreen(
    address: String,
    onCreateVirtual: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.sms_compose_blocked_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.sms_compose_blocked_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(top = 12.dp)
        )
        if (address.isNotBlank()) {
            Text(
                text = address,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 20.dp)
            )
        }
        Button(
            onClick = onCreateVirtual,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(top = 32.dp)
        ) {
            Text(stringResource(R.string.sms_compose_action_create))
        }
        OutlinedButton(
            onClick = onRestore,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            Text(stringResource(R.string.sms_compose_action_restore))
        }
        Text(
            text = stringResource(R.string.sms_compose_action_close),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 24.dp)
                .fillMaxWidth()
                .clickable(onClick = onClose)
                .padding(vertical = 8.dp),
            textAlign = TextAlign.Center
        )
    }
}

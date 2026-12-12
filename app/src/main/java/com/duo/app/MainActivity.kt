package com.duo.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.duo.app.ui.DuoApp
import com.duo.app.ui.theme.DuoTheme

class MainActivity : ComponentActivity() {
    private var oauthCallback by mutableStateOf<Uri?>(null)
    private var pairInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        oauthCallback = intent?.data?.takeIf { it.host == "auth" }
        pairInviteCode = readPairInvite(intent?.data)
        setContent {
            DuoTheme {
                DuoApp(
                    oauthCallback = oauthCallback,
                    onOAuthCallbackConsumed = { oauthCallback = null },
                    pairInviteCode = pairInviteCode,
                    onPairInviteConsumed = { pairInviteCode = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        oauthCallback = intent.data?.takeIf { it.host == "auth" }
        pairInviteCode = readPairInvite(intent.data)
    }
}


private fun readPairInvite(uri: Uri?): String? {
    if (uri?.scheme != "anna" || uri.host != "pair" || uri.path != "/invite") return null
    return uri.getQueryParameter("code")
        ?.uppercase()
        ?.filter { it in 'A'..'F' || it in '0'..'9' }
        ?.takeIf { it.length == 10 }
}

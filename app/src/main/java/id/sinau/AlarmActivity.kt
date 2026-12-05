package id.sinau

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sinau.system.Alarms
import id.sinau.system.Launch
import id.sinau.ui.Blek
import id.sinau.ui.BlekStyle
import id.sinau.ui.PillButton
import id.sinau.ui.Pose
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok
import id.sinau.ui.hm
import id.sinau.ui.rememberTicker
import java.time.Instant

/** Layar penuh saat alarm berbunyi, tampil di atas layar kunci. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(i: Intent) {
        val title = i.getStringExtra("title").orEmpty()
        val text = i.getStringExtra("text").orEmpty()
        val kind = i.getStringExtra("kind").orEmpty()
        val target = i.getStringExtra("target") ?: "home"
        val notifId = i.getIntExtra("notifId", 0)

        val stop = { Alarms.stop(this, notifId); finish() }
        val snooze = {
            Alarms.stop(this, notifId)
            Alarms.snooze(this, title, text, kind, target)
            finish()
        }
        val open = {
            Alarms.stop(this, notifId)
            // Buka kunci dulu (kalau terkunci), lalu ke layar terkait di Sinau.
            if (Build.VERSION.SDK_INT >= 26) {
                getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
            }
            startActivity(Launch.intent(this, target))
            finish()
        }

        BlekStyle.load(this)
        Tok.load(this)
        val opened = android.os.SystemClock.uptimeMillis()
        setContent {
            SinauTheme {
              androidx.compose.runtime.CompositionLocalProvider(id.sinau.ui.LocalScreenStart provides opened) {
                val now = rememberTicker(1_000L)
                val bg = if (kind == "deadline" || kind == "ujian") Tok.Pink else Tok.Blue
                Column(
                    Modifier.fillMaxSize().background(bg)
                        .statusBarsPadding().navigationBarsPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        Instant.ofEpochMilli(now).atZone(WIB).format(hm),
                        fontSize = 76.sp, style = MaterialTheme.typography.displayLarge, color = Tok.Ink,
                    )
                    Spacer(Modifier.height(18.dp))
                    Blek(if (kind == "deadline" || kind == "ujian") Pose.Panik else Pose.Alarm, 180.dp, on = bg)
                    Spacer(Modifier.height(18.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = Tok.Ink)
                    if (text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = Tok.Ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    PillButton("Matikan", onClick = stop, modifier = Modifier.fillMaxWidth(), large = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            "Tunda ${Alarms.SNOOZE_MIN} mnt", onClick = snooze, container = Tok.Card, content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                        PillButton(
                            "Buka Sinau", onClick = open, container = Tok.Card.copy(alpha = 0.6f), content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                    }
                }
              }
            }
        }
    }
}

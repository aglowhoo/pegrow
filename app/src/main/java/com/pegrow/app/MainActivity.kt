package com.pegrow.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import com.pegrow.app.ui.AppRoot
import com.pegrow.app.ui.PegrowTheme
import com.pegrow.app.ui.MainViewModel
import com.pegrow.app.ui.accent
import java.time.Duration
import java.time.Instant

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isSystemInDarkTheme()
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            val accent = vm.current.color.accent(dark, vm.colorStyle)
            PegrowTheme(dark, vm.colorStyle, accent) {
                AppRoot(vm, accent)
            }
        }
        finishSplashAfterAnimation()
    }

    /**
     * 起動画面は、動きが終わるまで画面の上に残してから消す。
     * 最初の描画は待たせないので、その裏でカーソルとキーボードの準備が進む
     */
    private fun finishSplashAfterAnimation() {
        splashScreen.setOnExitAnimationListener { splash ->
            val start = splash.iconAnimationStart
            val duration = splash.iconAnimationDuration
            val remaining = if (start != null && duration != null) {
                (duration - Duration.between(start, Instant.now())).toMillis().coerceIn(0, duration.toMillis())
            } else {
                0
            }
            splash.postDelayed({
                splash.animate().alpha(0f).setDuration(150).withEndAction(splash::remove).start()
            }, remaining)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // 裏にあったアプリをアイコンから開いたとき
        if (intent.action == Intent.ACTION_MAIN) {
            vm.closeSettings()
            vm.requestAddFocus()
        }
    }

    /** 起動したときと、ホームなどから戻ったときは、末尾の行ですぐ書けるようにする */
    override fun onStart() {
        super.onStart()
        vm.enterForeground()
    }

    override fun onStop() {
        if (!isChangingConfigurations) vm.leave()
        super.onStop()
    }
}

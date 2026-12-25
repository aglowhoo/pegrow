package com.pegrow.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pegrow.app.R

/** アプリに入っているものと、そのライセンス文（assets/licenses）。ライブラリやフォントを足したらここにも足す */
private enum class License(val title: Int, val about: Int, val file: String) {
    LIBRARIES(R.string.license_libraries_title, R.string.license_libraries_about, "Apache-2.0.txt"),
}

/** 設定から開く、ライセンスの画面 */
@Composable
internal fun LicensesScreen(onClose: () -> Unit) {
    val colors = LocalDotColors.current
    val assets = LocalContext.current.assets
    BackHandler(onBack = onClose)

    Page(stringResource(R.string.licenses), onClose) {
        License.entries.forEach { license ->
            val text = remember(license) {
                assets.open("licenses/${license.file}").bufferedReader().use { it.readText() }.trim('\n')
            }
            SectionTitle(stringResource(license.title))
            Text(
                stringResource(license.about),
                color = colors.ink,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Text(
                text,
                color = colors.sub,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

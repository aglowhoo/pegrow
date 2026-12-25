package com.pegrow.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.pegrow.app.R
import com.pegrow.app.data.backupDateLabel
import com.pegrow.app.data.backupFileName
import com.pegrow.app.data.itemCount
import java.time.LocalDate
import java.time.ZoneId

/** リストの画面と、設定の画面の切り替え */
@Composable
fun AppRoot(vm: MainViewModel, accent: Color) {
    // ファイルを選んだ結果を受け取れるように、どの画面でも登録しておく
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::exportBackup)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::readBackup)
    }

    if (vm.showSettings) {
        SettingsScreen(
            vm,
            onExport = { exporter.launch(backupFileName(LocalDate.now())) },
            // 中身で確かめるので、種類では絞らない
            onImport = { importer.launch(arrayOf("*/*")) },
        )
    } else {
        MainScreen(vm, accent)
    }

    vm.pendingImport?.let { ImportDialog(vm, it) }
}

@Composable
private fun ImportDialog(vm: MainViewModel, request: PendingImport) {
    AlertDialog(
        onDismissRequest = vm::cancelImport,
        title = { Text(stringResource(R.string.restore_title)) },
        text = {
            Text(
                stringResource(
                    R.string.restore_text,
                    request.fileName,
                    backupDateLabel(request.savedAt, ZoneId.systemDefault(), LocalDate.now()),
                    request.book.lists.size,
                    request.book.itemCount,
                    vm.book.lists.size,
                    vm.book.itemCount,
                ),
            )
        },
        confirmButton = { TextButton(onClick = vm::confirmImport) { Text(stringResource(R.string.restore)) } },
        dismissButton = { TextButton(onClick = vm::cancelImport) { Text(stringResource(R.string.cancel)) } },
    )
}

package sd.potato.ews.fieldapp.core.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Shares exported research files from `filesDir/exports/` via scoped [FileProvider] URIs
 * without granting broad external storage permissions.
 */
object LocalFileSharer {

    fun shareExportedFile(
        context: Context,
        absolutePath: String,
        mimeType: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val file = File(absolutePath)
        require(file.exists() && file.length() > 0L) {
            "الملف المُصدَّر غير موجود أو فارغ"
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

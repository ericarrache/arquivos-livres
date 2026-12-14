package app.arquivoslivres

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Raiz do app e diálogos
// ---------------------------------------------------------------------------

sealed interface Dlg {
    data class Rename(val file: File) : Dlg
    data object NewFolder : Dlg
    data object NewFile : Dlg
    data class Delete(val files: List<File>) : Dlg
    data class Zip(val files: List<File>) : Dlg
    data class Info(val file: File) : Dlg
    data object Sort : Dlg
    data object EmptyTrash : Dlg
}

@Composable
fun AppRoot(vm: FilesViewModel) {
    val snackbar = remember { SnackbarHostState() }
    var dlg by remember { mutableStateOf<Dlg?>(null) }

    LaunchedEffect(Unit) { vm.start() }
    LaunchedEffect(vm.message) {
        val m = vm.message
        if (m != null) {
            snackbar.showSnackbar(m)
            vm.message = null
        }
    }
    BackHandler(enabled = vm.canGoBack) { vm.handleBack() }

    if (vm.overlay == Overlay.SETTINGS) {
        SettingsScreen(vm, snackbar, onSort = { dlg = Dlg.Sort })
    } else if (vm.overlay == Overlay.TRASH) {
        TrashScreen(vm, snackbar, onEmpty = { dlg = Dlg.EmptyTrash })
    } else if (vm.overlay == Overlay.CATEGORY || vm.currentDir != null) {
        BrowserScreen(vm, snackbar, showDialog = { dlg = it })
    } else {
        HomeScreen(vm, snackbar)
    }

    val close = { dlg = null }
    when (val d = dlg) {
        null -> {}
        is Dlg.Rename -> InputDialog(
            title = stringResource(R.string.action_rename),
            label = stringResource(R.string.label_name),
            initial = d.file.name,
            confirmLabel = stringResource(R.string.action_rename),
            onDismiss = close,
            onConfirm = {
                vm.rename(d.file, it)
                dlg = null
            },
        )
        is Dlg.NewFolder -> InputDialog(
            title = stringResource(R.string.action_new_folder),
            label = stringResource(R.string.label_folder_name),
            initial = "",
            confirmLabel = stringResource(R.string.create),
            onDismiss = close,
            onConfirm = {
                vm.newFolder(it)
                dlg = null
            },
        )
        is Dlg.NewFile -> InputDialog(
            title = stringResource(R.string.action_new_file),
            label = stringResource(R.string.label_file_name),
            initial = "",
            confirmLabel = stringResource(R.string.create),
            onDismiss = close,
            onConfirm = {
                vm.newFile(it)
                dlg = null
            },
        )
        is Dlg.Zip -> InputDialog(
            title = stringResource(R.string.action_zip),
            label = stringResource(R.string.label_zip_name),
            initial = if (d.files.size == 1) d.files[0].nameWithoutExtension else "arquivos",
            confirmLabel = stringResource(R.string.create),
            onDismiss = close,
            onConfirm = {
                vm.zipSelected(d.files, it)
                dlg = null
            },
        )
        is Dlg.Delete -> DeleteDialog(
            count = d.files.size,
            defaultPermanent = !vm.useTrash,
            onDismiss = close,
            onConfirm = { permanent ->
                vm.delete(d.files, permanent)
                dlg = null
            },
        )
        is Dlg.Info -> InfoDialog(d.file, onDismiss = close)
        is Dlg.Sort -> SortDialog(vm, onDismiss = close)
        is Dlg.EmptyTrash -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.empty_trash)) },
            text = { Text(stringResource(R.string.empty_trash_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.emptyTrash()
                    dlg = null
                }) { Text(stringResource(R.string.empty_trash)) }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (vm.busy) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.working))
                }
            },
        )
    }
}

@Composable
fun InputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val dot = initial.lastIndexOf('.')
    val end = if (dot > 0) dot else initial.length
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, end))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.text) }, enabled = value.text.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun DeleteDialog(
    count: Int,
    defaultPermanent: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    var permanent by remember { mutableStateOf(defaultPermanent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title, count)) },
        text = {
            Column {
                Text(
                    if (permanent) stringResource(R.string.delete_permanent_warn)
                    else stringResource(R.string.delete_to_trash),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { permanent = !permanent }
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = permanent, onCheckedChange = { permanent = it })
                    Text(stringResource(R.string.delete_permanent_check))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(permanent) }) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun InfoDialog(file: File, onDismiss: () -> Unit) {
    var size by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(file) { size = withContext(Dispatchers.IO) { dirSize(file) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoLine(stringResource(R.string.info_name), file.name)
                InfoLine(stringResource(R.string.info_path), file.parent ?: "/")
                InfoLine(
                    stringResource(R.string.info_size),
                    size?.let { formatSize(it) } ?: stringResource(R.string.info_calculating),
                )
                if (file.isDirectory) {
                    InfoLine(stringResource(R.string.info_items), (file.list()?.size ?: 0).toString())
                }
                InfoLine(stringResource(R.string.info_modified), formatDate(file.lastModified()))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SortDialog(vm: FilesViewModel, onDismiss: () -> Unit) {
    val options = listOf(
        SortBy.NAME to R.string.sort_name,
        SortBy.DATE to R.string.sort_date,
        SortBy.SIZE to R.string.sort_size,
        SortBy.TYPE to R.string.sort_type,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_sort)) },
        text = {
            Column {
                for ((by, label) in options) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.updateSort(by, vm.ascending) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = vm.sortBy == by, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(label))
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.updateSort(vm.sortBy, !vm.ascending) }
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(checked = vm.ascending, onCheckedChange = { vm.updateSort(vm.sortBy, it) })
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.sort_ascending))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

// ---------------------------------------------------------------------------
// Linhas e ícones
// ---------------------------------------------------------------------------

private fun formatDate(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

fun categoryStyle(c: Category): Pair<ImageVector, Color> = when (c) {
    Category.IMAGES -> Icons.Filled.Image to Color(0xFF43A047)
    Category.VIDEOS -> Icons.Filled.Movie to Color(0xFFE53935)
    Category.AUDIO -> Icons.Filled.MusicNote to Color(0xFF8E24AA)
    Category.DOCUMENTS -> Icons.Filled.Description to Color(0xFF1E88E5)
    Category.APKS -> Icons.Filled.Android to Color(0xFF00897B)
    Category.ARCHIVES -> Icons.Filled.Archive to Color(0xFF6D4C41)
}

fun iconFor(item: FileItem): Pair<ImageVector, Color> {
    if (item.isDir) return Icons.Filled.Folder to Color(0xFFF2B01E)
    val cat = categoryOf(item.file)
    return if (cat != null) categoryStyle(cat) else Icons.Filled.InsertDriveFile to Color(0xFF78909C)
}

@Composable
fun FileIcon(item: FileItem) {
    val (icon, tint) = iconFor(item)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!item.isDir && isImage(item.file)) {
            AsyncImage(
                model = item.file,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(icon, contentDescription = null, tint = tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    item: FileItem,
    selected: Boolean,
    selecting: Boolean,
    showPath: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val subtitle = when {
        showPath -> item.file.parent ?: ""
        item.isDir -> stringResource(R.string.n_items, item.children) + " · " + formatDate(item.modified)
        else -> formatSize(item.size) + " · " + formatDate(item.modified)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileIcon(item)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selecting) Checkbox(checked = selected, onCheckedChange = null)
    }
}

@Composable
fun categoryLabel(c: Category): String = stringResource(
    when (c) {
        Category.IMAGES -> R.string.cat_images
        Category.VIDEOS -> R.string.cat_videos
        Category.AUDIO -> R.string.cat_audio
        Category.DOCUMENTS -> R.string.cat_documents
        Category.APKS -> R.string.cat_apks
        Category.ARCHIVES -> R.string.cat_archives
    },
)

@Composable
fun volumeLabel(vm: FilesViewModel, root: File): String {
    val first = vm.roots.firstOrNull()
    return if (first == null || root.absolutePath == first.absolutePath) {
        stringResource(R.string.storage_internal)
    } else {
        stringResource(R.string.storage_external, root.name)
    }
}

fun formatDateTime(ms: Long): String = formatDate(ms)

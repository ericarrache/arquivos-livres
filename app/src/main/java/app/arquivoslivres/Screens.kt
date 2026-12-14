package app.arquivoslivres

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File

// ---------------------------------------------------------------------------
// Permissão
// ---------------------------------------------------------------------------

@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.perm_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.perm_body),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onGrant) { Text(stringResource(R.string.perm_button)) }
        }
    }
}

// ---------------------------------------------------------------------------
// Início
// ---------------------------------------------------------------------------

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Tile(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VolumeCard(vm: FilesViewModel, root: File) {
    val volume = remember(root) { volumeInfo(root) }
    val isInternal = root.absolutePath == vm.roots.firstOrNull()?.absolutePath
    Card(onClick = { vm.openDir(root) }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isInternal) Icons.Filled.Storage else Icons.Filled.SdCard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Column(Modifier.padding(start = 16.dp)) {
                Text(volumeLabel(vm, root), style = MaterialTheme.typography.titleMedium)
                if (volume.total > 0) {
                    val used = (volume.total - volume.free).toFloat() / volume.total.toFloat()
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { used }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.storage_usage, formatSize(volume.free), formatSize(volume.total)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: FilesViewModel, snackbar: SnackbarHostState) {
    LaunchedEffect(Unit) { vm.refreshRoots() }
    val primary = vm.roots.first()
    val quick = remember(primary) {
        listOf(
            Triple(R.string.folder_download, Icons.Filled.Download, File(primary, "Download")),
            Triple(R.string.folder_camera, Icons.Filled.CameraAlt, File(primary, "DCIM")),
            Triple(R.string.folder_pictures, Icons.Filled.Image, File(primary, "Pictures")),
            Triple(R.string.folder_movies, Icons.Filled.Movie, File(primary, "Movies")),
            Triple(R.string.folder_music, Icons.Filled.MusicNote, File(primary, "Music")),
            Triple(R.string.folder_documents, Icons.Filled.Description, File(primary, "Documents")),
        ).filter { it.third.isDirectory }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { vm.openTrash() }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.trash))
                    }
                    IconButton(onClick = { vm.openSettings() }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .padding(pad)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.home_storage)) }
            items(vm.roots, span = { GridItemSpan(maxLineSpan) }) { root -> VolumeCard(vm, root) }

            if (quick.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.home_quick)) }
                items(quick) { (label, icon, dir) ->
                    Tile(icon, stringResource(label), MaterialTheme.colorScheme.primary) { vm.openDir(dir) }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.home_categories)) }
            items(Category.values().toList()) { cat ->
                val (icon, tint) = categoryStyle(cat)
                Tile(icon, categoryLabel(cat), tint) { vm.openCategory(cat) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Navegador de arquivos (pasta, busca e categoria)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(vm: FilesViewModel, snackbar: SnackbarHostState, showDialog: (Dlg) -> Unit) {
    val ctx = LocalContext.current
    val inCategory = vm.overlay == Overlay.CATEGORY
    val searchActive = vm.searchQuery != null && !inCategory
    val list: List<FileItem> = when {
        inCategory -> vm.categoryItems
        searchActive -> vm.searchResults
        else -> vm.items
    }
    val isLoading = when {
        inCategory -> vm.categoryLoading
        searchActive -> vm.searching
        else -> vm.loading
    }
    val selecting = vm.selection.isNotEmpty()

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionBar(vm, list, showDialog)
            } else if (searchActive) {
                SearchTopBar(vm)
            } else {
                NormalBar(vm, inCategory, showDialog)
            }
        },
        bottomBar = {
            val clip = vm.clipboard
            if (clip != null && !inCategory && !searchActive) PasteBar(vm, clip)
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize(),
        ) {
            if (!inCategory && !searchActive) Breadcrumbs(vm)
            if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (list.isEmpty() && !isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            searchActive && (vm.searchQuery ?: "").trim().length < 2 -> stringResource(R.string.search_min)
                            searchActive || inCategory -> stringResource(R.string.nothing_found)
                            else -> stringResource(R.string.empty_folder)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.file.absolutePath }) { item ->
                        FileRow(
                            item = item,
                            selected = item.file in vm.selection,
                            selecting = selecting,
                            showPath = searchActive || inCategory,
                            onClick = {
                                if (selecting) {
                                    vm.toggleSelect(item.file)
                                } else if (item.isDir) {
                                    vm.openDir(item.file)
                                } else {
                                    openFile(ctx, item.file)
                                }
                            },
                            onLongClick = { vm.toggleSelect(item.file) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NormalBar(vm: FilesViewModel, inCategory: Boolean, showDialog: (Dlg) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val dir = vm.currentDir
    val title = when {
        inCategory -> vm.category?.let { categoryLabel(it) } ?: ""
        dir == null -> ""
        vm.roots.any { it.absolutePath == dir.absolutePath } -> volumeLabel(vm, dir)
        else -> dir.name
    }
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = { vm.handleBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = {
            if (!inCategory) {
                IconButton(onClick = { vm.startSearch() }) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (!inCategory) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_new_folder)) },
                            onClick = {
                                menu = false
                                showDialog(Dlg.NewFolder)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_new_file)) },
                            onClick = {
                                menu = false
                                showDialog(Dlg.NewFile)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_sort)) },
                        onClick = {
                            menu = false
                            showDialog(Dlg.Sort)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.show_hidden)) },
                        trailingIcon = { Checkbox(checked = vm.showHidden, onCheckedChange = null) },
                        onClick = {
                            menu = false
                            vm.updateShowHidden(!vm.showHidden)
                            val cat = vm.category
                            if (inCategory && cat != null) vm.openCategory(cat)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_refresh)) },
                        onClick = {
                            menu = false
                            val cat = vm.category
                            if (inCategory && cat != null) vm.openCategory(cat) else vm.reload()
                        },
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(vm: FilesViewModel) {
    val focus = remember { FocusRequester() }
    TopAppBar(
        title = {
            TextField(
                value = vm.searchQuery ?: "",
                onValueChange = { vm.updateSearch(it) },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        navigationIcon = {
            IconButton(onClick = { vm.closeSearch() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(vm: FilesViewModel, list: List<FileItem>, showDialog: (Dlg) -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val files = vm.selection.toList()
    val single = files.singleOrNull()
    TopAppBar(
        title = { Text(stringResource(R.string.selected_n, files.size)) },
        navigationIcon = {
            IconButton(onClick = { vm.clearSelection() }) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
            }
        },
        actions = {
            IconButton(onClick = { vm.copySelection() }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_copy))
            }
            IconButton(onClick = { vm.cutSelection() }) {
                Icon(Icons.Filled.ContentCut, contentDescription = stringResource(R.string.action_cut))
            }
            IconButton(onClick = { showDialog(Dlg.Delete(files)) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_select_all)) },
                        onClick = {
                            menu = false
                            vm.selectAll(list)
                        },
                    )
                    if (single != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_rename)) },
                            onClick = {
                                menu = false
                                showDialog(Dlg.Rename(single))
                            },
                        )
                    }
                    if (files.all { it.isFile }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_share)) },
                            onClick = {
                                menu = false
                                shareFiles(ctx, files)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_zip)) },
                        onClick = {
                            menu = false
                            showDialog(Dlg.Zip(files))
                        },
                    )
                    if (single != null && single.isFile && single.extension.equals("zip", ignoreCase = true)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_unzip)) },
                            onClick = {
                                menu = false
                                vm.extractZip(single)
                            },
                        )
                    }
                    if (single != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_info)) },
                            onClick = {
                                menu = false
                                showDialog(Dlg.Info(single))
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun PasteBar(vm: FilesViewModel, clip: Clipboard) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (clip.cut) stringResource(R.string.clip_cut_n, clip.files.size)
                else stringResource(R.string.clip_copy_n, clip.files.size),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { vm.clearClipboard() }) { Text(stringResource(R.string.cancel)) }
            Button(onClick = { vm.paste() }) { Text(stringResource(R.string.paste_here)) }
        }
    }
}

@Composable
private fun Crumb(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
private fun Breadcrumbs(vm: FilesViewModel) {
    val dir = vm.currentDir ?: return
    val root = vm.roots.firstOrNull {
        dir.absolutePath == it.absolutePath || dir.absolutePath.startsWith(it.absolutePath + "/")
    } ?: return
    val parts = dir.absolutePath.removePrefix(root.absolutePath).split("/").filter { it.isNotEmpty() }
    val scroll = rememberScrollState()
    LaunchedEffect(dir, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crumb(volumeLabel(vm, root)) { vm.openDir(root) }
        var acc = root
        for (p in parts) {
            acc = File(acc, p)
            val target = acc
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Crumb(p) { vm.openDir(target) }
        }
    }
}

// ---------------------------------------------------------------------------
// Lixeira
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: FilesViewModel, snackbar: SnackbarHostState, onEmpty: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trash)) },
                navigationIcon = {
                    IconButton(onClick = { vm.handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (vm.trashItems.isNotEmpty()) {
                        IconButton(onClick = onEmpty) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = stringResource(R.string.empty_trash))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (vm.trashItems.isEmpty()) {
            Box(
                Modifier
                    .padding(pad)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.trash_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier
                    .padding(pad)
                    .fillMaxSize(),
            ) {
                items(vm.trashItems, key = { it.id }) { e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FileIcon(
                            FileItem(
                                file = File(e.name),
                                isDir = e.isDir,
                                size = e.size,
                                modified = e.deletedAt,
                                children = 0,
                            ),
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                formatSize(e.size) + " · " + formatDateTime(e.deletedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.restore(e) }) {
                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = stringResource(R.string.restore))
                        }
                        IconButton(onClick = { vm.deleteForever(e) }) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = stringResource(R.string.delete_forever))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Configurações
// ---------------------------------------------------------------------------

@Composable
private fun SwitchRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (desc != null) {
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: FilesViewModel, snackbar: SnackbarHostState, onSort: () -> Unit) {
    val ctx = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = { vm.handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            SwitchRow(stringResource(R.string.show_hidden), null, vm.showHidden) { vm.updateShowHidden(it) }
            SwitchRow(
                stringResource(R.string.settings_trash),
                stringResource(R.string.settings_trash_desc),
                vm.useTrash,
            ) { vm.updateUseTrash(it) }
            Text(
                stringResource(R.string.settings_sort),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSort() }
                    .padding(16.dp),
            )
            HorizontalDivider()
            Column(Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.about_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.about_body, BuildConfig.VERSION_NAME))
                TextButton(onClick = { openUrl(ctx, "https://github.com/ericarrache/arquivos-livres") }) {
                    Text(stringResource(R.string.about_source))
                }
            }
        }
    }
}

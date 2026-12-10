package com.hentaiverse.app.feature.bazaar.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipFilterEmptyState
import com.hentaiverse.app.core.ui.components.EquipmentFilterSortBar
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.components.rememberFilteredEquipment
import com.hentaiverse.app.feature.bazaar.data.MailAttachableEquip
import com.hentaiverse.app.feature.bazaar.data.MailAttachableItem
import com.hentaiverse.app.feature.bazaar.data.MailAttachment
import com.hentaiverse.app.feature.bazaar.data.MailAttachmentType
import com.hentaiverse.app.feature.character.data.EquipFilterState
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import java.text.NumberFormat
import java.util.Locale

private enum class ComposeAttachDialogType { ITEM, EQUIP, CREDITS, HATH }

// ─── MoogleMail (ss=mm) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BazaarMoogleMailScreen(navController: NavController) {
    val viewModel: BazaarMoogleMailViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    val subTabs = listOf(
        stringResource(R.string.mail_inbox),
        stringResource(R.string.mail_write),
        stringResource(R.string.mail_read),
        stringResource(R.string.mail_sent),
    )

    var showSendConfirm by remember { mutableStateOf(false) }
    var showTakeCodConfirm by remember { mutableStateOf(false) }
    var showReturnConfirm by remember { mutableStateOf(false) }
    var activeAttachDialog by remember { mutableStateOf<ComposeAttachDialogType?>(null) }
    var protectedEquipToConfirm by remember { mutableStateOf<MailAttachableEquip?>(null) }

    // 阅读邮件正文时按返回键先退回邮件列表
    BackHandler(enabled = state.detailPage != null) {
        viewModel.closeMailDetail()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_bazaar)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController, selectedIndex = 5)
            HvSubTabRow(subTabs, state.selectedTabIndex, { viewModel.selectTab(it) })
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            val isLoggedIn = state.listPage.isLoggedIn &&
                state.composePage.isLoggedIn &&
                (state.detailPage?.isLoggedIn != false)
            if (!isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            state.errorMessage?.let { err ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.sub_network_error, err),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.refresh() }) {
                            Text(stringResource(R.string.sub_retry))
                        }
                    }
                }
            }

            state.statusMessage?.let { msg ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (msg == "OK") stringResource(R.string.sub_action_success) else msg,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatus() }) {
                            Text(stringResource(R.string.sub_close))
                        }
                    }
                }
            }

            val detail = state.detailPage
            when {
                // ── Read Mail Detail View ─────────────────────────────────────
                detail != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { viewModel.closeMailDetail() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.sub_mm_back))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (detail.replyUrl != null) {
                                    OutlinedButton(onClick = { viewModel.replyToCurrentMail() }) {
                                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.sub_mm_reply))
                                    }
                                }
                                if (detail.canRecall || detail.canReturn) {
                                    OutlinedButton(
                                        onClick = { showReturnConfirm = true },
                                        enabled = !state.isSubmitting,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    ) {
                                        Text(stringResource(if (detail.canRecall) R.string.sub_mm_recall else R.string.sub_mm_return))
                                    }
                                }
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    detail.subject.ifBlank { "(No Subject)" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (detail.from.isNotBlank()) {
                                    Text("${stringResource(R.string.mail_from)}: ${detail.from}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (detail.to.isNotBlank()) {
                                    Text("${stringResource(R.string.sub_mm_to).substringBefore("（").substringBefore(" (")}: ${detail.to}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (detail.sentTime.isNotBlank()) {
                                    Text(
                                        "${stringResource(R.string.mail_sent_time)}: ${detail.sentTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                Text(detail.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (detail.attachments.isNotEmpty() || detail.canTakeAttachments) {
                            val isHistory = detail.attachments.all { it.isRemovedHistory }
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        stringResource(if (isHistory) R.string.sub_mm_attachments_claimed else R.string.sub_mm_attachments),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    detail.attachments.forEach { att ->
                                        MailAttachmentChip(att = att, language = language, numberFmt = numberFmt)
                                    }
                                    if (detail.codAmount > 0L) {
                                        Text(
                                            text = stringResource(R.string.sub_mm_cod_current, numberFmt.format(detail.codAmount)),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    if (detail.canTakeAttachments) {
                                        Button(
                                            onClick = {
                                                if (detail.codAmount > 0L) showTakeCodConfirm = true
                                                else viewModel.takeAttachments()
                                            },
                                            enabled = !state.isSubmitting,
                                        ) {
                                            Text(stringResource(R.string.sub_mm_take_attachments))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Write New Mail View (filter=new) ──────────────────────────
                state.selectedTabIndex == 1 -> {
                    val compose = state.composePage
                    val subjectMissing = state.composeSubject.isBlank()
                    val canAttachMore = compose.currentAttachments.size < 10 && !state.isSubmitting

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = state.composeTo,
                            onValueChange = { viewModel.setComposeTo(it) },
                            label = { Text(stringResource(R.string.sub_mm_to)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.composeSubject,
                            onValueChange = { viewModel.setComposeSubject(it) },
                            label = { Text(stringResource(R.string.sub_mm_subject)) },
                            placeholder = { Text(stringResource(R.string.sub_mm_subject_placeholder)) },
                            isError = subjectMissing,
                            supportingText = if (subjectMissing) {
                                { Text(stringResource(R.string.sub_mm_subject_required_hint)) }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.composeBody,
                            onValueChange = { viewModel.setComposeBody(it) },
                            label = { Text(stringResource(R.string.sub_mm_body)) },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Attachments Card (Items / Equipment / Credits / Hath + CoD)
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.sub_mm_attach_section, compose.currentAttachments.size),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (compose.currentAttachments.isNotEmpty()) {
                                        TextButton(
                                            onClick = { viewModel.removeAttachment(0) },
                                            enabled = !state.isSubmitting,
                                        ) {
                                            Text(
                                                stringResource(R.string.sub_mm_remove_all),
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }

                                // 4 Attachment Type Buttons
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = { activeAttachDialog = ComposeAttachDialogType.ITEM },
                                        enabled = canAttachMore,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) { Text(stringResource(R.string.sub_mm_attach_item)) }
                                    FilledTonalButton(
                                        onClick = { activeAttachDialog = ComposeAttachDialogType.EQUIP },
                                        enabled = canAttachMore,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) { Text(stringResource(R.string.sub_mm_attach_equip)) }
                                    FilledTonalButton(
                                        onClick = { activeAttachDialog = ComposeAttachDialogType.CREDITS },
                                        enabled = canAttachMore,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) { Text(stringResource(R.string.sub_mm_attach_credits)) }
                                    FilledTonalButton(
                                        onClick = { activeAttachDialog = ComposeAttachDialogType.HATH },
                                        enabled = canAttachMore,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) { Text(stringResource(R.string.sub_mm_attach_hath)) }
                                }

                                if (compose.currentAttachments.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.sub_mm_attach_empty),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    compose.currentAttachments.forEachIndexed { idx, att ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Box(Modifier.weight(1f)) {
                                                MailAttachmentChip(att = att, language = language, numberFmt = numberFmt)
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeAttachment(att.removeIndex ?: (idx + 1)) },
                                                enabled = !state.isSubmitting,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider()
                                    // CoD setting row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = state.composeCodInput,
                                            onValueChange = { viewModel.setComposeCodInput(it) },
                                            label = { Text(stringResource(R.string.sub_mm_cod_label)) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            onClick = { viewModel.applyCod() },
                                            enabled = !state.isSubmitting,
                                        ) {
                                            Text(stringResource(R.string.sub_mm_cod_set))
                                        }
                                    }
                                    if (compose.currentCod > 0L) {
                                        Text(
                                            text = stringResource(R.string.sub_mm_cod_current, numberFmt.format(compose.currentCod)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { showSendConfirm = true },
                            enabled = !state.isSubmitting && state.composeTo.isNotBlank() && state.composeSubject.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.sub_mm_send))
                        }
                    }
                }

                // ── Mail List View (Inbox / Read / Sent with parsed attachments) ──
                else -> {
                    val listPage = state.listPage
                    if (state.isLoadingPreviews) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(R.string.sub_mm_loading_previews),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (listPage.messages.isEmpty() && !state.isLoading) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                listPage.emptyMessage ?: stringResource(R.string.sub_mm_no_mail),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            items(listPage.messages, key = { "${it.mailId}_${it.sentTime}_${it.subject}" }) { msg ->
                                val preview = state.mailPreviews[msg.mailId]
                                ListItem(
                                    modifier = Modifier.clickable(enabled = msg.detailUrl.isNotBlank()) {
                                        viewModel.openMail(msg.detailUrl, msg.mailId)
                                    },
                                    headlineContent = {
                                        Text(
                                            msg.subject.ifBlank { "(No Subject)" },
                                            fontWeight = if (msg.isUnread) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    supportingContent = {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "${msg.senderOrRecipient} · ${msg.sentTime}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (preview != null && (preview.attachments.isNotEmpty() || preview.codAmount > 0L)) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    preview.attachments.forEach { att ->
                                                        MailAttachmentChip(
                                                            att = att,
                                                            language = language,
                                                            numberFmt = numberFmt,
                                                        )
                                                    }
                                                    if (preview.codAmount > 0L) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = MaterialTheme.colorScheme.errorContainer,
                                                        ) {
                                                            Text(
                                                                text = stringResource(R.string.sub_mm_cod_badge, numberFmt.format(preview.codAmount)),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    trailingContent = if (msg.readState.isNotBlank()) {
                                        {
                                            Text(
                                                msg.readState,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (msg.isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    } else null,
                                )
                                HorizontalDivider()
                            }
                        }

                        if (listPage.prevPageUrl != null || listPage.nextPageUrl != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                OutlinedButton(
                                    onClick = { listPage.prevPageUrl?.let { viewModel.loadPageUrl(it) } },
                                    enabled = listPage.prevPageUrl != null && !state.isLoading,
                                ) { Text(stringResource(R.string.sub_mm_prev_page)) }
                                OutlinedButton(
                                    onClick = { listPage.nextPageUrl?.let { viewModel.loadPageUrl(it) } },
                                    enabled = listPage.nextPageUrl != null && !state.isLoading,
                                ) { Text(stringResource(R.string.sub_mm_next_page)) }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Compose Attachment Dialogs ────────────────────────────────────────────
    when (activeAttachDialog) {
        ComposeAttachDialogType.ITEM -> {
            AttachItemDialog(
                items = state.composePage.attachableItems,
                language = language,
                numberFmt = numberFmt,
                onDismiss = { activeAttachDialog = null },
                onAttach = { itemId, count ->
                    activeAttachDialog = null
                    viewModel.attachItem(itemId, count)
                },
            )
        }
        ComposeAttachDialogType.EQUIP -> {
            AttachEquipDialog(
                equips = state.composePage.attachableEquips,
                language = language,
                onDismiss = { activeAttachDialog = null },
                onSelect = { eq ->
                    activeAttachDialog = null
                    if (eq.isProtected) {
                        protectedEquipToConfirm = eq
                    } else {
                        viewModel.attachEquip(eq.equipId)
                    }
                },
            )
        }
        ComposeAttachDialogType.CREDITS -> {
            AttachCurrencyDialog(
                title = stringResource(R.string.sub_mm_attach_credits),
                availableText = "${numberFmt.format(state.composePage.availableCredits)} Credits",
                maxAmount = state.composePage.availableCredits,
                onDismiss = { activeAttachDialog = null },
                onAttach = { amount ->
                    activeAttachDialog = null
                    viewModel.attachCredits(amount)
                },
            )
        }
        ComposeAttachDialogType.HATH -> {
            AttachCurrencyDialog(
                title = stringResource(R.string.sub_mm_attach_hath),
                availableText = "${numberFmt.format(state.composePage.availableHath)} Hath",
                maxAmount = state.composePage.availableHath,
                onDismiss = { activeAttachDialog = null },
                onAttach = { amount ->
                    activeAttachDialog = null
                    viewModel.attachHath(amount)
                },
            )
        }
        null -> Unit
    }

    protectedEquipToConfirm?.let { eq ->
        AlertDialog(
            onDismissRequest = { protectedEquipToConfirm = null },
            title = { Text(HvDictionary.equipment(eq.name, language)) },
            text = { Text(stringResource(R.string.sub_mm_protected_equip_warn)) },
            confirmButton = {
                Button(onClick = {
                    protectedEquipToConfirm = null
                    viewModel.attachEquip(eq.equipId)
                }) { Text(stringResource(R.string.sub_mm_attach_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { protectedEquipToConfirm = null }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }

    if (showSendConfirm) {
        AlertDialog(
            onDismissRequest = { showSendConfirm = false },
            title = { Text(stringResource(R.string.sub_mm_send)) },
            text = { Text(stringResource(R.string.sub_mm_send_confirm, state.composeTo.trim(), state.composeSubject.trim())) },
            confirmButton = {
                Button(onClick = {
                    showSendConfirm = false
                    viewModel.sendMail()
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showSendConfirm = false }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    if (showTakeCodConfirm) {
        val cod = state.detailPage?.codAmount ?: 0L
        AlertDialog(
            onDismissRequest = { showTakeCodConfirm = false },
            title = { Text(stringResource(R.string.sub_mm_take_attachments)) },
            text = { Text(stringResource(R.string.sub_mm_take_cod_confirm, numberFmt.format(cod))) },
            confirmButton = {
                Button(onClick = {
                    showTakeCodConfirm = false
                    viewModel.takeAttachments()
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showTakeCodConfirm = false }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    if (showReturnConfirm) {
        AlertDialog(
            onDismissRequest = { showReturnConfirm = false },
            title = { Text(stringResource(if (state.detailPage?.canRecall == true) R.string.sub_mm_recall else R.string.sub_mm_return)) },
            text = { Text(stringResource(R.string.sub_mm_return_confirm)) },
            confirmButton = {
                Button(onClick = {
                    showReturnConfirm = false
                    viewModel.returnOrRecallMail()
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showReturnConfirm = false }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }
}

@Composable
private fun MailAttachmentChip(
    att: MailAttachment,
    language: String,
    numberFmt: NumberFormat,
) {
    val (bgColor, fgColor, text) = when (att.type) {
        MailAttachmentType.EQUIPMENT -> Triple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = if (att.isRemovedHistory) 0.45f else 0.85f),
            MaterialTheme.colorScheme.onErrorContainer,
            HvDictionary.equipment(att.name, language),
        )
        MailAttachmentType.ITEM -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (att.isRemovedHistory) 0.45f else 0.85f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            "${numberFmt.format(att.count)}× ${HvDictionary.item(att.name, language)}",
        )
        MailAttachmentType.CREDITS -> Triple(
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (att.isRemovedHistory) 0.45f else 0.85f),
            MaterialTheme.colorScheme.onSecondaryContainer,
            "${numberFmt.format(att.count)} Credits",
        )
        MailAttachmentType.HATH -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (att.isRemovedHistory) 0.45f else 0.85f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            "${numberFmt.format(att.count)} Hath",
        )
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bgColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun AttachItemDialog(
    items: List<MailAttachableItem>,
    language: String,
    numberFmt: NumberFormat,
    onDismiss: () -> Unit,
    onAttach: (itemId: String, count: Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<MailAttachableItem?>(null) }
    var countText by remember { mutableStateOf("1") }

    val filtered = remember(items, query, language) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) items
        else items.filter {
            it.name.lowercase().contains(q) || HvDictionary.item(it.name, language).lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sub_mm_attach_item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chosen != null) {
                    val sel = chosen!!
                    Text(HvDictionary.item(sel.name, language), fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.sub_mm_funds, numberFmt.format(sel.quantity)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = countText,
                        onValueChange = { countText = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.sub_mm_amount_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.sub_mm_search_hint)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = null) } }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.itemId }) { item ->
                            val zh = HvDictionary.item(item.name, language)
                            ListItem(
                                modifier = Modifier.clickable {
                                    chosen = item
                                    countText = "1"
                                },
                                headlineContent = { Text(zh, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = if (zh != item.name) {
                                    { Text(item.name, style = MaterialTheme.typography.labelSmall) }
                                } else null,
                                trailingContent = {
                                    Text("x${numberFmt.format(item.quantity)}", style = MaterialTheme.typography.labelSmall)
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (chosen != null) {
                val count = countText.toLongOrNull() ?: 0L
                Button(
                    onClick = { onAttach(chosen!!.itemId, count.coerceAtMost(chosen!!.quantity)) },
                    enabled = count > 0L,
                ) { Text(stringResource(R.string.sub_mm_attach_confirm)) }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (chosen != null) chosen = null else onDismiss() }) {
                Text(stringResource(R.string.sub_cancel))
            }
        },
    )
}

@Composable
private fun AttachEquipDialog(
    equips: List<MailAttachableEquip>,
    language: String,
    onDismiss: () -> Unit,
    onSelect: (MailAttachableEquip) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filterState by remember { mutableStateOf(EquipFilterState()) }
    val textFiltered = remember(equips, query, language) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) equips
        else equips.filter {
            it.name.lowercase().contains(q) || HvDictionary.equipment(it.name, language).lowercase().contains(q)
        }
    }
    val filteredResult = rememberFilteredEquipment(
        items = textFiltered,
        filterState = filterState,
        language = language,
        nameSelector = { it.name },
        qualitySelector = { EquipmentQuality.fromName(it.name) },
    )
    val displayedEquips = filteredResult.items

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sub_mm_attach_equip)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.sub_mm_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = null) } }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (textFiltered.isNotEmpty()) {
                    EquipmentFilterSortBar(
                        state = filterState,
                        facets = filteredResult.facets,
                        matchedCount = displayedEquips.size,
                        totalCount = filteredResult.totalCount,
                        onStateChange = { filterState = it },
                    )
                }
                if (textFiltered.isNotEmpty() && displayedEquips.isEmpty()) {
                    EquipFilterEmptyState(onReset = { filterState = filterState.reset() })
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(displayedEquips, key = { it.equipId }) { eq ->
                            ListItem(
                                modifier = Modifier.clickable { onSelect(eq) },
                                headlineContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (eq.isProtected) {
                                            Text("🛡️", style = MaterialTheme.typography.bodySmall)
                                        }
                                        EquipmentStyledName(
                                            rawName = eq.name,
                                            quality = EquipmentQuality.fromName(eq.name),
                                            language = language,
                                            nameStyle = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            showEnglishSubtitle = HvDictionary.isZh(language),
                                        )
                                    }
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.sub_cancel)) }
        },
    )
}

@Composable
private fun AttachCurrencyDialog(
    title: String,
    availableText: String,
    maxAmount: Long,
    onDismiss: () -> Unit,
    onAttach: (Long) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.sub_mm_funds, availableText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.sub_mm_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAttach(amount) },
                enabled = amount > 0L && (maxAmount <= 0L || amount <= maxAmount),
            ) { Text(stringResource(R.string.sub_mm_attach_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.sub_cancel)) }
        },
    )
}

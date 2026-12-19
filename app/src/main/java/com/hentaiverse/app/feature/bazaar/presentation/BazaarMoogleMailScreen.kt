package com.hentaiverse.app.feature.bazaar.presentation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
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
import com.hentaiverse.app.feature.bazaar.domain.PendingMailStatus
import com.hentaiverse.app.feature.character.data.EquipFilterState
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ComposeAttachDialogType { ITEM, EQUIP, CREDITS, HATH }

// ─── MoogleMail (ss=mm) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BazaarMoogleMailScreen(navController: NavController) {
    val viewModel: BazaarMoogleMailViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingMails by viewModel.pendingOutgoingMails.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }
    val queuedTimeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.sub_mm_equip_link_copied)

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
            val mailLogicalKeys = listOf("inbox", "write", "read", "sent")
            val orderedMailKeys = com.hentaiverse.app.core.data.preferences.LocalUiLayoutConfig.current.normalizedMailTabs()
            val orderedMailTabs = orderedMailKeys.map { key ->
                val idx = mailLogicalKeys.indexOf(key).coerceAtLeast(0)
                subTabs[idx]
            }
            val currentMailKey = mailLogicalKeys.getOrElse(state.selectedTabIndex) { "inbox" }
            val displayMailIdx = orderedMailKeys.indexOf(currentMailKey).coerceAtLeast(0)
            HvSubTabRow(
                tabs = orderedMailTabs,
                selectedIndex = displayMailIdx,
                onTabSelected = { displayIdx ->
                    val key = orderedMailKeys.getOrNull(displayIdx) ?: return@HvSubTabRow
                    val logicalIdx = mailLogicalKeys.indexOf(key)
                    if (logicalIdx >= 0) viewModel.selectTab(logicalIdx)
                },
            )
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
                            when (msg) {
                                "OK" -> stringResource(R.string.sub_action_success)
                                BazaarMoogleMailViewModel.QUEUED_IN_BATTLE_MARKER ->
                                    stringResource(R.string.sub_mm_queued_in_battle)
                                else -> translateMailServerMessage(msg, language)
                            },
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
                            SelectionContainer {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        detail.subject.ifBlank { stringResource(R.string.sub_mm_no_subject) },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (detail.from.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "${stringResource(R.string.mail_from)}: ${detail.from}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(detail.from))
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.sub_mm_copied_sender, detail.from),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.ContentCopy,
                                                    contentDescription = stringResource(R.string.sub_mm_copy_sender),
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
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
                                    if (detail.body.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(detail.body))
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.sub_mm_copied_body),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    stringResource(R.string.sub_mm_copy_body),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                    }
                                }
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
                                        val eqUrl = att.resolvedEquipUrl()
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            MailAttachmentChip(att = att, language = language, numberFmt = numberFmt)
                                            if (att.type == MailAttachmentType.EQUIPMENT && !eqUrl.isNullOrBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = eqUrl,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TextButton(
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(eqUrl))
                                                            Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.sub_mm_copy_equip_link),
                                                            style = MaterialTheme.typography.labelSmall,
                                                        )
                                                    }
                                                }
                                            }
                                        }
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
                                    // CoD setting row (supports thousand separators & k/m shorthand)
                                    val parsedCodPreview = remember(state.composeCodInput) {
                                        MoogleMailComposeHelper.parseAmount(state.composeCodInput)
                                    }
                                    val codVisualTransformation = remember { AmountThousandSeparatorTransformation() }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = state.composeCodInput,
                                            onValueChange = { viewModel.setComposeCodInput(it) },
                                            label = { Text(stringResource(R.string.sub_mm_cod_label)) },
                                            placeholder = { Text("500k / 1.5m") },
                                            supportingText = if (parsedCodPreview != null && parsedCodPreview > 0L) {
                                                {
                                                    Text(
                                                        MoogleMailComposeHelper.formatAmountPreview(
                                                            parsedCodPreview,
                                                            "Credits",
                                                        ),
                                                    )
                                                }
                                            } else null,
                                            visualTransformation = codVisualTransformation,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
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
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AssistChip(
                                            onClick = { viewModel.applyCodUnitSuffix('k') },
                                            label = { Text("k (×1,000)") },
                                        )
                                        AssistChip(
                                            onClick = { viewModel.applyCodUnitSuffix('m') },
                                            label = { Text("m (×1,000,000)") },
                                        )
                                    }
                                    if (compose.currentCod > 0L) {
                                        Text(
                                            text = stringResource(R.string.sub_mm_cod_current, numberFmt.format(compose.currentCod)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }

                                    HorizontalDivider()
                                    // HVU-style auto-append attachment summary toggle & live preview
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.setAutoAppendAttachments(!state.autoAppendAttachments) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sub_mm_auto_append_attachments),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Switch(
                                            checked = state.autoAppendAttachments,
                                            onCheckedChange = { viewModel.setAutoAppendAttachments(it) },
                                        )
                                    }
                                    if (state.autoAppendAttachments) {
                                        val previewBlock = remember(compose.currentAttachments, compose.currentCod) {
                                            MoogleMailComposeHelper.formatAttachmentBlock(
                                                attachments = compose.currentAttachments,
                                                codAmount = compose.currentCod,
                                            )
                                        }
                                        if (previewBlock.isNotEmpty()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = stringResource(R.string.sub_mm_auto_append_preview),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(
                                                        text = previewBlock,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = FontFamily.Monospace,
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(8.dp),
                                                    )
                                                }
                                            }
                                        }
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
                    val isSentTab = state.selectedTabIndex == 3
                    val queuedForThisTab = if (isSentTab) pendingMails else emptyList()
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
                    if (listPage.messages.isEmpty() && queuedForThisTab.isEmpty() && !state.isLoading) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                listPage.emptyMessage?.let { translateMailEmptyMessage(it, language) }
                                    ?: stringResource(R.string.sub_mm_no_mail),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        val isLandscape = LocalIsLandscape.current
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            if (queuedForThisTab.isNotEmpty()) {
                                items(queuedForThisTab, key = { "queued_${it.id}" }) { qMail ->
                                    val (badgeText, badgeBg, badgeFg) = when (qMail.status) {
                                        PendingMailStatus.QUEUED -> Triple(
                                            stringResource(R.string.sub_mm_status_queued),
                                            MaterialTheme.colorScheme.tertiaryContainer,
                                            MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        PendingMailStatus.SENDING -> Triple(
                                            stringResource(R.string.sub_mm_status_sending),
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        PendingMailStatus.FAILED -> Triple(
                                            stringResource(R.string.sub_mm_status_send_failed),
                                            MaterialTheme.colorScheme.errorContainer,
                                            MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                    ListItem(
                                        headlineContent = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    qMail.subject.ifBlank { stringResource(R.string.sub_mm_no_subject) },
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Surface(shape = RoundedCornerShape(4.dp), color = badgeBg) {
                                                    Text(
                                                        text = badgeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = badgeFg,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        },
                                        supportingContent = {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.sub_mm_sent_meta,
                                                        qMail.to,
                                                        queuedTimeFmt.format(Date(qMail.createdAtMillis)),
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (qMail.body.isNotBlank()) {
                                                    Text(
                                                        text = qMail.body,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (!qMail.errorMessage.isNullOrBlank()) {
                                                    Text(
                                                        text = qMail.errorMessage,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        },
                                        trailingContent = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (qMail.status == PendingMailStatus.FAILED) {
                                                    TextButton(
                                                        onClick = { viewModel.retryPendingMail(qMail.id) },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    ) {
                                                        Text(stringResource(R.string.sub_mm_retry), style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                                if (qMail.status != PendingMailStatus.SENDING) {
                                                    TextButton(
                                                        onClick = { viewModel.cancelPendingMail(qMail.id) },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.sub_cancel),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.error,
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                    )
                                    HorizontalDivider()
                                }
                            }
                            adaptiveItems(listPage.messages, isLandscape = isLandscape, key = { "${it.mailId}_${it.sentTime}_${it.subject}" }) { msg ->
                                val preview = state.mailPreviews[msg.mailId]
                                ListItem(
                                    modifier = Modifier.clickable(enabled = msg.detailUrl.isNotBlank() || msg.mailId.isNotBlank()) {
                                        viewModel.openMail(msg.detailUrl, msg.mailId)
                                    },
                                    headlineContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                msg.subject.ifBlank { stringResource(R.string.sub_mm_no_subject) },
                                                fontWeight = if (msg.isUnread) FontWeight.Bold else FontWeight.Normal,
                                                modifier = Modifier.weight(1f, fill = false),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (msg.isReturned || msg.isRecalled) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            if (msg.isReturned) R.string.sub_mm_tag_returned
                                                            else R.string.sub_mm_tag_recalled,
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            } else if (msg.isArchivedLocally) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.sub_mm_local_archive),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    supportingContent = {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (isSentTab) {
                                                    stringResource(R.string.sub_mm_sent_meta, msg.senderOrRecipient, msg.sentTime)
                                                } else {
                                                    "${msg.senderOrRecipient} · ${msg.sentTime}"
                                                },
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
                                            if (isSentTab) {
                                                val isNeverRead = msg.readState.trim().equals("never", ignoreCase = true)
                                                if (isNeverRead) {
                                                    Text(
                                                        text = stringResource(R.string.sub_mm_recipient_unread),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = stringResource(R.string.sub_mm_recipient_read_label),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                        )
                                                        Text(
                                                            text = translateMailReadState(msg.readState, language),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    translateMailReadState(msg.readState, language),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (msg.isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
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
                unitLabel = "Credits",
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
                unitLabel = "Hath",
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
                    val parsedCount = remember(countText) { MoogleMailComposeHelper.parseAmount(countText) }
                    val visualTransformation = remember { AmountThousandSeparatorTransformation() }
                    com.hentaiverse.app.core.ui.components.HvItemLabel(sel.name, HvDictionary.item(sel.name, language))
                    Text(
                        stringResource(R.string.sub_mm_funds, numberFmt.format(sel.quantity)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = countText,
                        onValueChange = { countText = MoogleMailComposeHelper.sanitizeAmountInput(it) },
                        label = { Text(stringResource(R.string.sub_mm_amount_label)) },
                        supportingText = {
                            if (parsedCount != null && parsedCount > 0L) {
                                Text(MoogleMailComposeHelper.formatAmountPreview(parsedCount, ""))
                            } else {
                                Text(stringResource(R.string.sub_mm_amount_hint))
                            }
                        },
                        visualTransformation = visualTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = { countText = MoogleMailComposeHelper.applyUnitSuffix(countText, 'k') },
                            label = { Text("k") },
                        )
                        AssistChip(
                            onClick = { countText = sel.quantity.toString() },
                            label = { Text(stringResource(R.string.sub_mm_amount_max)) },
                        )
                    }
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
                                headlineContent = { com.hentaiverse.app.core.ui.components.HvItemLabel(item.name, zh) },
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
                val count = MoogleMailComposeHelper.parseAmount(countText) ?: 0L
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
    unitLabel: String,
    availableText: String,
    maxAmount: Long,
    onDismiss: () -> Unit,
    onAttach: (Long) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    val amount = remember(amountText) { MoogleMailComposeHelper.parseAmount(amountText) ?: 0L }
    val exceedsBalance = maxAmount > 0L && amount > maxAmount
    val visualTransformation = remember { AmountThousandSeparatorTransformation() }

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
                    onValueChange = { amountText = MoogleMailComposeHelper.sanitizeAmountInput(it) },
                    label = { Text(stringResource(R.string.sub_mm_amount_label)) },
                    placeholder = { Text("500k / 1.5m") },
                    isError = exceedsBalance,
                    supportingText = {
                        when {
                            exceedsBalance -> Text(
                                "${MoogleMailComposeHelper.formatAmountPreview(amount, unitLabel)} · ${stringResource(R.string.sub_mm_amount_exceeds)}",
                            )
                            amount > 0L -> Text(MoogleMailComposeHelper.formatAmountPreview(amount, unitLabel))
                            else -> Text(stringResource(R.string.sub_mm_amount_hint))
                        }
                    },
                    visualTransformation = visualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssistChip(
                        onClick = { amountText = MoogleMailComposeHelper.applyUnitSuffix(amountText, 'k') },
                        label = { Text("k") },
                    )
                    AssistChip(
                        onClick = { amountText = MoogleMailComposeHelper.applyUnitSuffix(amountText, 'm') },
                        label = { Text("m") },
                    )
                    if (maxAmount > 0L) {
                        AssistChip(
                            onClick = { amountText = maxAmount.toString() },
                            label = { Text(stringResource(R.string.sub_mm_amount_max)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAttach(amount) },
                enabled = amount > 0L && !exceedsBalance,
            ) { Text(stringResource(R.string.sub_mm_attach_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.sub_cancel)) }
        },
    )
}

private fun translateMailEmptyMessage(message: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return message
    val trimmed = message.trim()
    return when {
        trimmed.contains("no new mail", ignoreCase = true) ||
            trimmed.contains("no unread", ignoreCase = true) -> "当前没有新邮件。"
        trimmed.contains("no messages in your inbox", ignoreCase = true) ||
            trimmed.contains("inbox is empty", ignoreCase = true) -> "收件箱暂无邮件。"
        trimmed.contains("no sent", ignoreCase = true) -> "发件箱暂无邮件。"
        trimmed.contains("no read", ignoreCase = true) -> "暂无已读邮件。"
        trimmed.contains("no messages", ignoreCase = true) ||
            trimmed.contains("no mail", ignoreCase = true) -> "当前文件夹没有邮件。"
        else -> trimmed
    }
}

private fun translateMailReadState(readState: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return readState
    return when (readState.trim().lowercase()) {
        "no", "unread", "new", "never" -> "未读"
        "yes", "read", "opened" -> "已读"
        "returned" -> "已退回"
        "recalled" -> "已撤回"
        "attachments", "attached" -> "含附件"
        "cod" -> "货到付款"
        else -> readState
    }
}

private fun translateMailServerMessage(message: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return message
    val trimmed = message.trim()
    return when {
        trimmed.contains("mail has been sent", ignoreCase = true) ||
            trimmed.contains("message has been sent", ignoreCase = true) -> "邮件已发送。"
        trimmed.contains("attachments have been", ignoreCase = true) ||
            trimmed.contains("moved to your inventory", ignoreCase = true) -> "附件已领取至背包。"
        trimmed.contains("returned to sender", ignoreCase = true) -> "邮件已退回给发件人。"
        trimmed.contains("recalled", ignoreCase = true) -> "邮件已撤回。"
        trimmed.contains("invalid or missing recipient", ignoreCase = true) ->
            "收件人无效或为空：请填写对方的 E-Hentai 论坛用户名（非数字 UID / 人格名），且不能发给自己。"
        trimmed.contains("recipient", ignoreCase = true) && trimmed.contains("not found", ignoreCase = true) -> "未找到该收件人。"
        trimmed.contains("subject", ignoreCase = true) && trimmed.contains("required", ignoreCase = true) -> "请填写邮件主题。"
        else -> trimmed
    }
}

package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.components.HvSubTabRow

// ─── MoogleMail (ss=mm) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BazaarMoogleMailScreen(navController: NavController) {
    val viewModel: BazaarMoogleMailViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val subTabs = listOf(
        stringResource(R.string.mail_inbox),
        stringResource(R.string.mail_write),
        stringResource(R.string.mail_read),
        stringResource(R.string.mail_sent),
    )

    var showSendConfirm by remember { mutableStateOf(false) }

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
                // Read Mail Detail View
                detail != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextButton(onClick = { viewModel.closeMailDetail() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sub_mm_back))
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(detail.subject.ifBlank { "(No Subject)" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (detail.from.isNotBlank()) {
                                    Text("${stringResource(R.string.mail_from)}: ${detail.from}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (detail.sentTime.isNotBlank()) {
                                    Text("${stringResource(R.string.mail_sent_time)}: ${detail.sentTime}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                Text(detail.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (detail.attachments.isNotEmpty() || detail.canTakeAttachments) {
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        stringResource(R.string.sub_mm_attachments),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    detail.attachments.forEach { att ->
                                        Text("• $att", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (detail.canTakeAttachments) {
                                        Button(
                                            onClick = { viewModel.takeAttachments() },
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

                // Write New Mail View (filter=new)
                state.selectedTabIndex == 1 -> {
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
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.composeBody,
                            onValueChange = { viewModel.setComposeBody(it) },
                            label = { Text(stringResource(R.string.sub_mm_body)) },
                            minLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.composeCredits,
                            onValueChange = { viewModel.setComposeCredits(it) },
                            label = { Text(stringResource(R.string.sub_mm_attach_credits)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { showSendConfirm = true },
                            enabled = !state.isSubmitting && state.composeTo.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.sub_mm_send))
                        }
                    }
                }

                // Mail List View (inbox / read / sent)
                else -> {
                    val listPage = state.listPage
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
                                ListItem(
                                    modifier = Modifier.clickable(enabled = msg.detailUrl.isNotBlank()) {
                                        viewModel.openMail(msg.detailUrl)
                                    },
                                    headlineContent = {
                                        Text(
                                            msg.subject.ifBlank { "(No Subject)" },
                                            fontWeight = if (msg.isUnread) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            "${msg.senderOrRecipient} · ${msg.sentTime}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingContent = {
                                        Text(
                                            if (msg.isUnread) stringResource(R.string.sub_mm_unread) else msg.readState.ifBlank { stringResource(R.string.sub_mm_read) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (msg.isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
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
                                ) {
                                    Text(stringResource(R.string.sub_mm_prev_page))
                                }
                                OutlinedButton(
                                    onClick = { listPage.nextPageUrl?.let { viewModel.loadPageUrl(it) } },
                                    enabled = listPage.nextPageUrl != null && !state.isLoading,
                                ) {
                                    Text(stringResource(R.string.sub_mm_next_page))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSendConfirm) {
        AlertDialog(
            onDismissRequest = { showSendConfirm = false },
            title = { Text(stringResource(R.string.sub_mm_send)) },
            text = { Text(stringResource(R.string.sub_mm_send_confirm, state.composeTo.trim())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSendConfirm = false
                        viewModel.sendMail()
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSendConfirm = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }
}

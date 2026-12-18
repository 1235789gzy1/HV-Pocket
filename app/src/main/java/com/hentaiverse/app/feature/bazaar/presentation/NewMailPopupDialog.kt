package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDetailPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailSummary
import com.hentaiverse.app.feature.bazaar.domain.MailMonitorState

/**
 * 全局应用内新邮件弹窗：
 * - 展示新到的未读邮件列表；
 * - 点击任意邮件可在弹窗内直接预览正文（支持自由长按复制）与快速回复；
 * - 点击「前往邮局」直接跳转莫古力邮局页面（优先级高于战斗页面，方便战斗中收发邮件）。
 */
@Composable
fun NewMailPopupDialog(
    state: MailMonitorState,
    onPreviewMail: (MoogleMailSummary) -> Unit,
    onClosePreview: () -> Unit,
    onSendQuickReply: (MoogleMailDetailPage, String, () -> Unit) -> Unit,
    onOpenMailScreen: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state.popupMails.isEmpty() && state.previewMailSummary == null) return

    var replyText by remember(state.previewDetail?.replyUrl) { mutableStateOf("") }
    var showReplyBox by remember(state.previewDetail?.replyUrl) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Mail, contentDescription = null) },
        title = {
            if (state.previewMailSummary != null) {
                Text(
                    text = state.previewDetail?.subject?.ifBlank { stringResource(R.string.sub_mm_no_subject) }
                        ?: state.previewMailSummary.subject.ifBlank { stringResource(R.string.sub_mm_no_subject) },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(stringResource(R.string.mail_popup_title, state.popupMails.size))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.previewMailSummary != null) {
                    // ── 邮件预览 & 快速回复视图 ──
                    if (state.isLoadingPreview) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.mail_popup_loading))
                        }
                    } else if (state.previewDetail != null) {
                        val detail = state.previewDetail
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (detail.from.isNotBlank()) {
                                    Text(
                                        text = "${stringResource(R.string.mail_from)}: ${detail.from}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (detail.sentTime.isNotBlank()) {
                                    Text(
                                        text = detail.sentTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                Text(
                                    text = detail.body.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }

                        if (detail.attachments.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.mail_popup_has_attachments, detail.attachments.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }

                        if (!state.quickReplyStatus.isNullOrBlank()) {
                            Text(
                                text = if (state.quickReplyStatus == "QUEUED") {
                                    stringResource(R.string.sub_mm_queued_in_battle)
                                } else {
                                    state.quickReplyStatus
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (detail.replyUrl != null) {
                            if (!showReplyBox) {
                                OutlinedButton(
                                    onClick = { showReplyBox = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.mail_popup_quick_reply))
                                }
                            } else {
                                OutlinedTextField(
                                    value = replyText,
                                    onValueChange = { replyText = it },
                                    label = { Text(stringResource(R.string.mail_popup_reply_hint)) },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        onSendQuickReply(detail, replyText) {
                                            replyText = ""
                                            showReplyBox = false
                                        }
                                    },
                                    enabled = replyText.isNotBlank() && !state.isSendingQuickReply,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (state.isSendingQuickReply) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(stringResource(R.string.sub_mm_send))
                                }
                            }
                        }
                    } else if (!state.quickReplyStatus.isNullOrBlank()) {
                        Text(
                            text = state.quickReplyStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    // ── 新邮件列表视图（点击预览） ──
                    Text(
                        text = stringResource(R.string.mail_popup_tap_to_preview),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.popupMails.take(5).forEach { mail ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPreviewMail(mail) },
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = mail.subject.ifBlank { stringResource(R.string.sub_mm_no_subject) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${mail.senderOrRecipient} · ${mail.sentTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenMailScreen()
                },
            ) {
                Text(stringResource(R.string.mail_popup_open_inbox))
            }
        },
        dismissButton = {
            if (state.previewMailSummary != null) {
                TextButton(onClick = onClosePreview) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.sub_mm_back))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.mail_popup_later))
                }
            }
        },
    )
}

package com.example.synapse.feature.support

import androidx.compose.ui.res.stringResource
import com.example.synapse.R
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import com.example.synapse.feature.discovery.DiscoveryPage
import com.example.synapse.feature.schedule.ScheduleDiscardDialog
import com.example.synapse.feature.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun CustomerInquiryScreen(
    viewModel: CustomerInquiryViewModel,
    isDebugBuild: Boolean,
    onBack: () -> Unit,
    onReturnToSettings: () -> Unit,
) {
    val state = viewModel.state
    var showDiscard by remember { mutableStateOf(false) }
    val requestBack = {
        when (state.page) {
            InquiryPage.Form -> if (state.draft.hasContent) showDiscard = true else {
                viewModel.clearAfterLeaving()
                onBack()
            }
            InquiryPage.Success -> viewModel.returnToForm()
            InquiryPage.Failure -> viewModel.returnToForm()
        }
    }
    BackHandler(enabled = true) { requestBack() }
    if (showDiscard) {
        ScheduleDiscardDialog(
            onKeepEditing = { showDiscard = false },
            onDiscard = {
                showDiscard = false
                viewModel.clearAfterLeaving()
                onBack()
            },
        )
    }

    when (state.page) {
        InquiryPage.Form -> InquiryForm(viewModel, state, isDebugBuild, requestBack)
        InquiryPage.Success -> InquirySuccess(state.receiptId.orEmpty(), state.isDevelopmentMock, requestBack, onReturnToSettings)
        InquiryPage.Failure -> InquiryFailure(state.submissionMessage, requestBack, viewModel::submit)
    }
}

@Composable
private fun InquiryForm(
    viewModel: CustomerInquiryViewModel,
    state: CustomerInquiryUiState,
    isDebugBuild: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.setAttachment(it.toString()) }
    }

    DiscoveryPage(
        title = stringResource(R.string.customer_inquiry_title, stringResource(R.string.app_name)),
        onBack = onBack,
        actions = {
            if (!isDebugBuild) {
                Text("문의 서버 연동 전입니다. 아직 문의가 전송되지 않습니다.",
                    color = SettingsMuted, style = SettingsTextStyle, fontSize = 12.sp, lineHeight = 17.sp)
            }
            state.submissionMessage?.let {
                Text(it, color = SettingsAccent, style = SettingsTextStyle, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Button(
                onClick = viewModel::submit,
                enabled = state.draft.isValid && !state.isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    disabledContainerColor = SettingsLavender,
                    disabledContentColor = SettingsMuted,
                ),
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("전송 중", style = SettingsTextStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("문의 제출", style = SettingsTextStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            InquiryTypeField(state.draft.type, viewModel::chooseType)
            InquiryTextField(
                label = "제목 *",
                fieldTag = "customer-inquiry-title",
                value = state.draft.title,
                placeholder = "제목을 입력해 주세요",
                singleLine = true,
                isError = state.showValidationErrors && !state.draft.titleIsValid,
                errorText = "제목을 입력해 주세요.",
                onValueChange = viewModel::updateTitle,
            )
            InquiryTextField(
                label = "문의 내용 *",
                fieldTag = "customer-inquiry-message",
                value = state.draft.message,
                placeholder = "어떤 문제가 있었는지 알려 주세요",
                singleLine = false,
                isError = state.showValidationErrors && !state.draft.messageIsValid,
                errorText = "문의 내용을 입력해 주세요.",
                onValueChange = viewModel::updateMessage,
            )
            AttachmentPicker(
                uri = state.draft.attachmentUri?.let(Uri::parse),
                onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemove = { viewModel.setAttachment(null) },
            )
            if (isDebugBuild) DebugScenarioPicker(state.debugScenario, viewModel::setDebugScenario)
        }
    }
}

@Composable
private fun InquiryTypeField(selected: InquiryType, onSelect: (InquiryType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("문의 유형", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.fillMaxWidth()) {
            SettingsPanel(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(selected.label, Modifier.weight(1f), style = SettingsTextStyle,
                        color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 20.sp)
                    Text(if (expanded) "⌃" else "⌄", color = SettingsMuted, fontSize = 18.sp)
                }
            }
            if (expanded) {
                Spacer(Modifier.height(5.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, SettingsOutline),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        InquiryType.entries.forEach { option ->
                            val isSelected = option == selected
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) SettingsLavender else Color.Transparent)
                                    .clickable { onSelect(option); expanded = false }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(option.label, Modifier.weight(1f), style = SettingsTextStyle,
                                    color = if (isSelected) SettingsAccent else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                                if (isSelected) com.example.synapse.feature.today.LineIcon("check", SettingsAccent, Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InquiryTextField(
    label: String,
    fieldTag: String,
    value: String,
    placeholder: String,
    singleLine: Boolean,
    isError: Boolean,
    errorText: String,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SettingsFieldLabel(label.removeSuffix(" *"), required = true)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().testTag(fieldTag),
            placeholder = { Text(placeholder, style = SettingsTextStyle, color = SettingsMuted, fontSize = 14.sp) },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 4,
            maxLines = if (singleLine) 1 else 6,
            isError = isError,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
            ),
            colors = settingsFieldColors(),
            supportingText = if (isError) {
                { Text(errorText, style = SettingsTextStyle, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            } else null,
        )
    }
}

@Composable
private fun AttachmentPicker(uri: Uri?, onPick: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = uri?.let { target -> withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(target)?.use(BitmapFactory::decodeStream) }.getOrNull()
        } }
    }
    val outlineColor = SettingsOutline
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("이미지 첨부 (선택)", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRoundRect(
                    color = outlineColor,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()))),
                )
            }.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                .clickable(enabled = uri == null, onClick = onPick)
                .padding(12.dp),
        ) {
            if (uri == null) {
                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    ImageOutlineIcon(SettingsAccent, Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("이미지 선택 · 개인정보 가림 후 첨부", style = SettingsTextStyle,
                        color = SettingsMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (bitmap != null) {
                        Image(bitmap!!.asImageBitmap(), contentDescription = "첨부 이미지 미리보기",
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.size(72.dp).background(SettingsLavender, RoundedCornerShape(10.dp)))
                    }
                    Text("이미지가 첨부되었어요", Modifier.weight(1f), style = SettingsTextStyle,
                        color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    TextButton(onClick = onRemove) { Text("삭제", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun ImageOutlineIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(w * .12f, h * .14f),
            size = androidx.compose.ui.geometry.Size(w * .76f, h * .72f), cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(tint, radius = w * .07f, center = androidx.compose.ui.geometry.Offset(w * .67f, h * .37f))
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .2f, h * .73f); lineTo(w * .43f, h * .49f); lineTo(w * .58f, h * .63f); lineTo(w * .7f, h * .52f); lineTo(w * .81f, h * .67f)
        }
        drawPath(path, tint, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DebugScenarioPicker(scenario: DebugMockScenario, onChange: (DebugMockScenario) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("개발용 Mock 응답 테스트", style = SettingsTextStyle, color = SettingsMuted,
            fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(DebugMockScenario.Success to "접수 성공", DebugMockScenario.Failure to "전송 실패").forEach { (option, label) ->
                val selected = option == scenario
                Surface(
                    modifier = Modifier.weight(1f).clickable { onChange(option) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) SettingsLavender else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) SettingsAccent else SettingsOutline),
                ) {
                    Text(label, Modifier.padding(horizontal = 10.dp, vertical = 9.dp), textAlign = TextAlign.Center,
                        style = SettingsTextStyle, color = if (selected) SettingsAccent else MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun InquirySuccess(receiptId: String, isDevelopmentMock: Boolean, onBack: () -> Unit, onReturnToSettings: () -> Unit) {
    DiscoveryPage("고객 문의", onBack, actions = {
        SettingsAction("설정으로 돌아가기", onClick = onReturnToSettings)
    }) {
        Spacer(Modifier.height(80.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SettingsSuccessBadge()
            Text("문의가 접수되었어요", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("접수 번호", style = SettingsTextStyle, color = SettingsMuted, fontSize = 13.sp)
            Text(receiptId, style = SettingsTextStyle, color = SettingsAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("문의 내용을 확인한 뒤 안내드리겠습니다.", style = SettingsTextStyle, color = SettingsMuted,
                fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
            if (isDevelopmentMock) {
                Text("개발용 테스트 접수 · 실제 고객 문의 서버에는 전송되지 않았어요.",
                    style = SettingsTextStyle, color = SettingsMuted, fontSize = 12.sp, lineHeight = 18.sp,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun InquiryFailure(message: String?, onBack: () -> Unit, onRetry: () -> Unit) {
    DiscoveryPage("고객 문의", onBack, actions = {
        SettingsAction("다시 시도", onClick = onRetry)
    }) {
        Spacer(Modifier.height(96.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(76.dp).background(Color(0xFFFFE9E8), CircleShape), contentAlignment = Alignment.Center) {
                Text("!", color = MaterialTheme.colorScheme.error, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            Text("전송하지 못했어요", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(message ?: "문의 전송 중 오류가 발생했어요.", style = SettingsTextStyle,
                color = MaterialTheme.colorScheme.error, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
            Text("작성한 내용은 그대로 유지돼요.", style = SettingsTextStyle, color = SettingsMuted,
                fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        }
    }
}

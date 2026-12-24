package io.github.matguitarist.benchlog.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.model.AttachmentKind
import io.github.matguitarist.benchlog.model.DeviceCategory
import io.github.matguitarist.benchlog.model.PartCondition
import io.github.matguitarist.benchlog.model.PartKind
import io.github.matguitarist.benchlog.model.PartUseStatus
import io.github.matguitarist.benchlog.model.RepairStatus
import java.io.File

fun statusLabelRes(status: RepairStatus, isShop: Boolean = false): Int = when (status) {
    RepairStatus.INTAKE -> R.string.status_intake
    RepairStatus.DIAGNOSING -> R.string.status_diagnosing
    RepairStatus.AWAITING_APPROVAL -> R.string.status_awaiting_approval
    RepairStatus.WAITING_ON_PARTS -> R.string.status_waiting_on_parts
    RepairStatus.IN_PROGRESS -> R.string.status_in_progress
    RepairStatus.READY -> R.string.status_ready
    RepairStatus.PICKED_UP -> if (isShop) R.string.status_done else R.string.status_picked_up
    RepairStatus.CANCELLED -> R.string.status_cancelled
}

fun categoryLabelRes(category: DeviceCategory): Int = when (category) {
    DeviceCategory.COMPUTER -> R.string.category_computer
    DeviceCategory.PHONE -> R.string.category_phone
    DeviceCategory.TABLET -> R.string.category_tablet
    DeviceCategory.CONSOLE -> R.string.category_console
    DeviceCategory.HANDHELD -> R.string.category_handheld
    DeviceCategory.OTHER -> R.string.category_other
}

fun attachmentKindLabelRes(kind: AttachmentKind): Int = when (kind) {
    AttachmentKind.INTAKE -> R.string.photo_kind_intake
    AttachmentKind.PROGRESS -> R.string.photo_kind_progress
    AttachmentKind.FINAL -> R.string.photo_kind_final
    AttachmentKind.DOCUMENT -> R.string.photo_kind_document
}

fun partUseStatusLabelRes(status: PartUseStatus): Int = when (status) {
    PartUseStatus.NEEDED -> R.string.part_status_needed
    PartUseStatus.ORDERED -> R.string.part_status_ordered
    PartUseStatus.RECEIVED -> R.string.part_status_received
    PartUseStatus.INSTALLED -> R.string.part_status_installed
}

fun partKindLabelRes(kind: PartKind): Int = when (kind) {
    PartKind.PART -> R.string.part_kind_part
    PartKind.ACCESSORY -> R.string.part_kind_accessory
    PartKind.CABLE -> R.string.part_kind_cable
    PartKind.CONTROLLER -> R.string.part_kind_controller
    PartKind.GAME -> R.string.part_kind_game
    PartKind.SUPPLY -> R.string.part_kind_supply
}

fun partConditionLabelRes(condition: PartCondition): Int = when (condition) {
    PartCondition.NEW -> R.string.condition_new
    PartCondition.USED -> R.string.condition_used
    PartCondition.REFURBISHED -> R.string.condition_refurbished
}

/** The button that adds to a list. */
@Composable
fun AddButton(description: String, tag: String, onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag(tag)
    ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = description)
    }
}

@Composable
fun StatusPill(
    status: RepairStatus,
    isShop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val style = StatusInk.forStatus(status)
    Surface(
        color = style.background,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = stringResource(statusLabelRes(status, isShop)),
            color = style.foreground,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SmallBadge(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = background,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = foreground,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PhotoViewerDialog(
    file: File,
    title: String,
    onDismiss: () -> Unit
) {
    val bitmap = remember(file.absolutePath) {
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = Color.White
                )
            }
        }
    }
}

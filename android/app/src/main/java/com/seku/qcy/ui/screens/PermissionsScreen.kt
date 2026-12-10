package com.seku.qcy.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.QcyTheme

fun requiredBlePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
    )
} else {
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
}

@Composable
fun PermissionsGateScreen(
    deniedOnce: Boolean,
    isAndroid12Plus: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = QcyIcons.Bluetooth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }

            Text(
                text = if (isAndroid12Plus) {
                    "Yakındaki cihazlar izni gerekli"
                } else {
                    "Bluetooth taraması için konum izni gerekli"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (isAndroid12Plus) {
                    "QCY kulaklığınızı bulmak, pil seviyesini okumak ve ANC ile ekolayzır ayarlarını iletmek için Bluetooth tarama ve bağlantı izni gerekiyor."
                } else {
                    "Android bu sürümde Bluetooth LE cihazlarını taramak için konum izni ister. Konum bilginiz kaydedilmez veya paylaşılmaz."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            QcyCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionReasonRow(
                        title = if (isAndroid12Plus) "Cihaz tarama ve bağlantı" else "Bluetooth LE taraması",
                        detail = "Yakındaki QCY kulaklıklarını listeler ve doğrudan bağlanır.",
                    )
                    PermissionReasonRow(
                        title = "Yalnızca yerel iletişim",
                        detail = "Hesap açmanız gerekmez; kontroller doğrudan kulaklığa gider.",
                    )
                }
            }

            if (deniedOnce) {
                Text(
                    text = "İzin reddedildi. Devam etmek için izni tekrar onaylayabilir veya uygulama ayarlarından açabilirsiniz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onRequestPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = if (deniedOnce) "İzni tekrar iste" else "İzin ver",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (deniedOnce) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = "Uygulama ayarlarını aç",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionReasonRow(
    title: String,
    detail: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun BluetoothOffScreen(
    onEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = QcyIcons.BluetoothOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(34.dp),
                )
            }

            Text(
                text = "Bluetooth kapalı",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "Kulaklığınızı bulmak ve ayarlarını yönetmek için Bluetooth'u açın.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onEnableBluetooth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = "Bluetooth'u aç",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            OutlinedButton(
                onClick = onOpenBluetoothSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = "Bluetooth ayarlarına git",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionsGatePreview() {
    QcyTheme {
        PermissionsGateScreen(
            deniedOnce = true,
            isAndroid12Plus = true,
            onRequestPermissions = {},
            onOpenSettings = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BluetoothOffPreview() {
    QcyTheme(darkTheme = true) {
        BluetoothOffScreen(
            onEnableBluetooth = {},
            onOpenBluetoothSettings = {},
        )
    }
}

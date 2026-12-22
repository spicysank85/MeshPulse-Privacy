package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh

private data class FaqItem(val question: String, val answer: String)

private val meshFaqItems = listOf(
    FaqItem(
        question = "Why does MeshPulse ask for Location permission?",
        answer = "Android requires foreground Location permission to read your Wi-Fi network name (SSID), mesh node BSSID (MAC address), frequency band, and nearby Wi-Fi scan results. MeshPulse never reads, stores, or uploads GPS coordinates."
    ),
    FaqItem(
        question = "Why do I only see 1 mesh point?",
        answer = "Make sure Android's device Location (GPS toggle) is turned ON and Location permission is set to 'While using the app', then tap Scan Again in Auto-Detect. Note that Android limits active Wi-Fi scans to 4 every 2 minutes."
    ),
    FaqItem(
        question = "Which mesh Wi-Fi systems are supported?",
        answer = "MeshPulse works with multi-point systems that share an SSID, including Google Nest Wifi Pro, eero, TP-Link Deco, Netgear Orbi, ASUS AiMesh, UniFi, and standard multi-AP setups."
    ),
    FaqItem(
        question = "How is approximate distance between points calculated?",
        answer = "Distances are estimated in meters and feet from real Wi-Fi signal strength (RSSI) using an indoor path-loss model. Walls, floors, metal appliances, and interference affect accuracy, so treat values as helpful placement estimates."
    ),
    FaqItem(
        question = "Where is my speed test history stored?",
        answer = "Everything stays locally on your device. No account is required, and there are no ads or analytics trackers. You can delete individual tests or uninstall the app to clear all data."
    ),
    FaqItem(
        question = "Why do all tests appear under 5 GHz in Compare?",
        answer = "Android automatically decides which radio band (2.4, 5, or 6 GHz) your phone connects to during a test. Use Auto-Detect's Smart mode to group multi-band radios into physical mesh points, and run tests while connected on another band to populate that filter."
    )
)

const val PRIVACY_POLICY_URL = "https://spicysank85.github.io/MeshPulse---Privacy/"

const val PRIVACY_SUMMARY_TEXT =
    "MeshPulse Privacy Summary\n" +
        "• No account, ads, or analytics trackers.\n" +
        "• All mesh points, labels, and speed test history are stored locally on your device.\n" +
        "• Foreground Location permission is required by Android solely to read connected/nearby Wi-Fi SSID, BSSID, and scan results. GPS coordinates are never tracked or uploaded.\n" +
        "• Speed tests connect directly over HTTPS to public test endpoints (Cloudflare, with CacheFly/OVH download fallbacks).\n" +
        "• Shared reports are exported only when you tap Share via Android's system share sheet.\n" +
        "• Full Policy: $PRIVACY_POLICY_URL"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutPrivacySheet(
    onDismiss: () -> Unit,
    onOpenPrivacyPolicy: (String) -> Unit,
    onCopyPrivacySummary: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expandedIndex by remember { mutableStateOf<Int?>(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PulseCyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = PulseCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.about_version_label, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_about_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = InkSecondary
                    )
                }
            }

            // Disclaimer Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SignalFair.copy(alpha = 0.08f))
                    .border(1.dp, SignalFair.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = SignalFair,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.about_disclaimer_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SignalFair
                    )
                }
                Text(
                    text = stringResource(R.string.about_disclaimer_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary
                )
            }

            // Privacy Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurfaceHigh)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = PulseCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.about_privacy_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.about_privacy_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Button(
                    onClick = { onOpenPrivacyPolicy(PRIVACY_POLICY_URL) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_privacy_policy_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.about_open_privacy_policy),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = { onCopyPrivacySummary(PRIVACY_SUMMARY_TEXT) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_privacy_summary_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = PulseCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.about_copy_privacy),
                        color = PulseCyan
                    )
                }
            }

            // Expandable FAQ Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = PulseCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.about_faq_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                meshFaqItems.forEachIndexed { idx, item ->
                    val expanded = expandedIndex == idx
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateSurfaceHigh)
                            .border(
                                width = 1.dp,
                                color = if (expanded) PulseCyan.copy(alpha = 0.45f) else HairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                expandedIndex = if (expanded) null else idx
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("faq_item_$idx")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.question,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (expanded) PulseCyan else InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = InkTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Text(
                                text = item.answer,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseCyan,
                    contentColor = InkOnAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = stringResource(R.string.cd_close_sheet),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

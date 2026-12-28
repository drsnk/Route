package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.LiveTunnelCounters
import com.example.model.SiteBlockVerdict
import com.example.model.SiteCheckResult
import com.example.model.VpnTunnelStatus
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.SignalEmerald

@Composable
fun DnsSecurityCard(
    encryptedDohEnabled: Boolean,
    vpnStatus: VpnTunnelStatus,
    counters: LiveTunnelCounters,
    siteCheckResult: SiteCheckResult?,
    isCheckingSite: Boolean,
    onToggleEncryptedDoh: (Boolean) -> Unit,
    onCheckSite: (String) -> Unit,
    onClearSiteCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var domainInput by rememberSaveable { mutableStateOf("") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Encrypted DNS over HTTPS",
                        tint = if (encryptedDohEnabled) SignalEmerald else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Encrypted DNS (DoH)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Prevents ISP DNS tampering · Game packets stay direct (0 ms ping impact)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = encryptedDohEnabled,
                    onCheckedChange = onToggleEncryptedDoh,
                    modifier = Modifier.testTag("switch_encrypted_doh")
                )
            }

            if (vpnStatus == VpnTunnelStatus.CONNECTED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DoH: ${counters.dohQueriesEncrypted} encrypted · ${counters.dnsCacheHits} cached",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalEmerald
                    )
                    Text(
                        text = counters.lastDnsRaceWinner,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))

            Text(
                text = "ON-DEMAND ISP BLOCK DETECTOR",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tests whether a site is blocked by DNS tampering, DPI/SNI reset, or IP filtering. Runs only when you tap Check.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = {
                        domainInput = it
                        if (siteCheckResult != null) onClearSiteCheck()
                    },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (domainInput.isNotBlank() && !isCheckingSite) {
                                onCheckSite(domainInput)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("site_check_input")
                )
                Button(
                    onClick = { onCheckSite(domainInput) },
                    enabled = domainInput.isNotBlank() && !isCheckingSite,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("site_check_button")
                ) {
                    if (isCheckingSite) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Check website status",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Check", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (siteCheckResult != null) {
                val accent = when (siteCheckResult.verdict) {
                    SiteBlockVerdict.ACCESSIBLE -> SignalEmerald
                    SiteBlockVerdict.DNS_TAMPERED -> BaselineAmber
                    SiteBlockVerdict.SNI_OR_DPI_BLOCKED,
                    SiteBlockVerdict.IP_OR_TIMEOUT_BLOCKED,
                    SiteBlockVerdict.ERROR -> AlertCoral
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = siteCheckResult.verdict.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                        if (siteCheckResult.tlsRttMs > 0) {
                            Text(
                                text = "TLS ${siteCheckResult.tlsRttMs} ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = siteCheckResult.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface
                    )
                    if (siteCheckResult.ispDnsIps.isNotEmpty() || siteCheckResult.dohDnsIps.isNotEmpty()) {
                        Text(
                            text = "ISP DNS: ${siteCheckResult.ispDnsIps.joinToString().ifEmpty { "Blocked/None" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "DoH DNS: ${siteCheckResult.dohDnsIps.joinToString().ifEmpty { "None" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

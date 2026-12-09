/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.ChannelPing
import io.github.efimov_r.ultraping.data.ChannelStatus
import io.github.efimov_r.ultraping.data.IpInfo
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.PingMethod
import io.github.efimov_r.ultraping.data.PingResult
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.hasCountryMismatch
import io.github.efimov_r.ultraping.ui.compose.UltraButton
import io.github.efimov_r.ultraping.ui.compose.UltraCard
import io.github.efimov_r.ultraping.ui.compose.UltraIconButton
import io.github.efimov_r.ultraping.ui.compose.UltraTopBar
import io.github.efimov_r.ultraping.ui.theme.ULTRA_CARD_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_TEXT_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_MIN_HEIGHT
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SCREEN_BOTTOM_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme
import io.github.efimov_r.ultraping.util.CountryUtil
import io.github.efimov_r.ultraping.util.PingFormat

private val PROGRESS_STROKE_WIDTH = 2.dp
private val VPN_ICON_SIZE = 20.dp
private val CHANNEL_LABEL_GAP = 8.dp

@Composable
fun MainScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        UltraTopBar(
            title = stringResource(R.string.app_name),
            actions = {
                UltraIconButton(onClick = onOpenSettings) {
                    Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings))
                }
            },
        )

        val snapshot = state.snapshot
        if (snapshot == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = ULTRA_SIDE_PADDING),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isLoaded) {
                    Text(
                        text = stringResource(if (state.isRefreshing) R.string.refreshing else R.string.main_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = ULTRA_SECTION_GAP),
            ) {
                item {
                    IpCard(
                        snapshot = snapshot,
                        modifier = Modifier.padding(horizontal = ULTRA_SIDE_PADDING),
                    )
                }
                item { ServersHeader(snapshot.timeMillis) }
                if (snapshot.results.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.servers_empty),
                            modifier = Modifier.padding(horizontal = ULTRA_SIDE_PADDING),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(snapshot.results, key = { it.serverId }) { r -> ServerRow(r, snapshot.isVpn) }
            }
        }

        RefreshButton(isRefreshing = state.isRefreshing, onClick = onRefresh)
    }
}

// Каналы IPv4 и IPv6: внешний адрес и страна или почему их нет; замер шёл через VPN — сверху об этом;
// страны по каналам разные — снизу об этом
@Composable
private fun IpCard(snapshot: Snapshot, modifier: Modifier = Modifier) {
    UltraCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(ULTRA_CARD_PADDING),
            verticalArrangement = Arrangement.spacedBy(ULTRA_CARD_PADDING),
        ) {
            NetworkLine(snapshot.network)
            if (snapshot.isVpn) VpnBlock()
            ChannelBlock(stringResource(R.string.ipv4), snapshot.ipv4, snapshot.ipv4Status)
            ChannelBlock(stringResource(R.string.ipv6), snapshot.ipv6, snapshot.ipv6Status)
            if (snapshot.hasCountryMismatch) {
                Text(
                    text = "⚠ " + stringResource(R.string.countries_differ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

// Сеть замера: значок и название; сети не было — «Нет сети» цветом ошибки
@Composable
private fun NetworkLine(network: NetworkType) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val icon = when (network) {
            NetworkType.WIFI -> R.drawable.ic_wifi
            NetworkType.CELLULAR -> R.drawable.ic_cellular
            else -> null
        }
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(VPN_ICON_SIZE),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        }
        Text(
            text = stringResource(PingFormat.networkName(network)),
            style = MaterialTheme.typography.titleMedium,
            color = if (network == NetworkType.NONE) MaterialTheme.colorScheme.error else Color.Unspecified,
        )
    }
}

@Composable
private fun VpnBlock() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_vpn),
            contentDescription = null,
            modifier = Modifier.size(VPN_ICON_SIZE),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        Column {
            Text(text = stringResource(R.string.vpn_on), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.vpn_on_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Подпись канала; ниже адрес и страна, а нет адреса — «Нет» или «Не работает: адрес выдан, ответа нет»
@Composable
private fun ChannelBlock(label: String, ip: IpInfo?, status: ChannelStatus) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (ip == null) {
            val isBroken = status == ChannelStatus.NO_RESPONSE
            Text(
                text = stringResource(if (isBroken) R.string.ip_status_no_response else R.string.ip_status_no_address),
                style = MaterialTheme.typography.bodyLarge,
                color = if (isBroken) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        Text(text = ip.ip, style = MaterialTheme.typography.titleMedium)
        ip.countryCode?.let { code ->
            Text(
                text = if (CountryUtil.isCountry(code)) "${CountryUtil.flag(code)} ${CountryUtil.name(code)}" else code,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

// «Серверы» и время замера; ниже — что за два числа у серверов
@Composable
private fun ServersHeader(timeMillis: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ULTRA_SIDE_PADDING, end = ULTRA_SIDE_PADDING, top = ULTRA_SECTION_GAP),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.servers_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.updated_at, PingFormat.time(timeMillis)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.ping_pair_legend),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}

// Название и адрес слева, справа каналы сервера: «IPv4 71/177 мс», «IPv6 нет ответа»; канала нет у сервера — строки
// нет; имя не разрешилось — «имя не найдено»
@Composable
private fun ServerRow(result: PingResult, isVpn: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_ROW_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = result.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = result.host,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))

        Column(horizontalAlignment = Alignment.End) {
            if (!result.isResolved) {
                Text(
                    text = stringResource(R.string.ping_dns_error),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            result.v4?.let { c -> ChannelLine(stringResource(R.string.ipv4), c, isVpn) }
            result.v6?.let { c -> ChannelLine(stringResource(R.string.ipv6), c, isVpn) }
        }
    }
}

// «IPv4 71/177 мс»; цвет — по значению, которому верить (под VPN — по второму); ниже потери, если были
@Composable
private fun ChannelLine(label: String, channel: ChannelPing, isVpn: Boolean) {
    val res = LocalResources.current
    Column(horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(CHANNEL_LABEL_GAP))
            Text(
                text = PingFormat.channelValue(res, channel),
                style = MaterialTheme.typography.titleMedium,
                color = pingColor(PingFormat.mainQuality(channel, isVpn)),
            )
        }
        PingFormat.lostNote(res, channel)?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun pingColor(quality: PingFormat.Quality): Color = when (quality) {
    PingFormat.Quality.GOOD -> MaterialTheme.colorScheme.primary
    PingFormat.Quality.FAIR -> MaterialTheme.colorScheme.tertiary
    PingFormat.Quality.BAD -> MaterialTheme.colorScheme.error
}

@Composable
private fun RefreshButton(isRefreshing: Boolean, onClick: () -> Unit) {
    UltraButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = ULTRA_SIDE_PADDING, end = ULTRA_SIDE_PADDING, top = ULTRA_SECTION_GAP, bottom = ULTRA_SCREEN_BOTTOM_PADDING)
            .height(ULTRA_ROW_MIN_HEIGHT),
        enabled = !isRefreshing,
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(ButtonDefaults.IconSize),
                color = LocalContentColor.current,
                strokeWidth = PROGRESS_STROKE_WIDTH,
            )
        } else {
            Icon(painterResource(R.drawable.ic_refresh), contentDescription = null)
        }
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(if (isRefreshing) R.string.refreshing else R.string.refresh))
    }
}

private fun previewChannel(address: String, avgMs: Long?, firstByteMs: Long?, lost: Int = 0) =
    ChannelPing(address, PingMethod.ICMP, avgMs, firstByteMs, lost, 3)

private val PREVIEW_SNAPSHOT = Snapshot(
    timeMillis = System.currentTimeMillis(),
    ipv4 = IpInfo("203.0.113.7", "GE"),
    ipv6 = IpInfo("2001:db8:85a3::8a2e:370:7334", "DE"),
    ipv4Status = ChannelStatus.OK,
    ipv6Status = ChannelStatus.OK,
    results = listOf(
        PingResult("yandex", "Yandex", "ya.ru", previewChannel("77.88.55.242", 64, 131), previewChannel("2a02:6b8::2:242", 70, 140)),
        PingResult("google_dns", "Google DNS", "8.8.8.8", previewChannel("8.8.8.8", 31, 66, lost = 1), null),
        PingResult("github", "GitHub", "github.com", previewChannel("140.82.121.4", 148, 301), null),
        PingResult("down", "Down", "10.0.0.1", previewChannel("10.0.0.1", null, null, lost = 3), null),
        PingResult("bad", "Typo", "no.such.host", null, null),
    ),
    isVpn = false,
    network = NetworkType.WIFI,
)

@PreviewLightDark
@Composable
private fun MainScreenPreview() {
    UltraPingTheme {
        MainScreen(
            state = MainUiState(snapshot = PREVIEW_SNAPSHOT, isLoaded = true),
            onRefresh = {},
            onOpenSettings = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MainScreenBrokenV6Preview() {
    UltraPingTheme {
        MainScreen(
            state = MainUiState(
                snapshot = PREVIEW_SNAPSHOT.copy(ipv6 = null, ipv6Status = ChannelStatus.NO_RESPONSE, isVpn = true),
                isLoaded = true,
            ),
            onRefresh = {},
            onOpenSettings = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MainScreenEmptyPreview() {
    UltraPingTheme {
        MainScreen(state = MainUiState(isLoaded = true), onRefresh = {}, onOpenSettings = {})
    }
}

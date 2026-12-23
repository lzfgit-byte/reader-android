package com.ghs.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.ghs.mobile.core.model.Item
import com.ghs.mobile.core.model.ItemType
import com.ghs.mobile.core.model.ReaderKind
import com.ghs.mobile.core.model.ReadingProgress
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.CardDefaults
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog

/**
 * 条目卡片。
 *
 * 单列/双列共用同一种卡片（封面在上、标题/星标在下）：
 * [ItemCardLayout.GRID] 双列（封面裁切铺满）、[ItemCardLayout.LIST] 单列一行一个等比放大
 * 且封面不裁切（Fit 整张显示）；卡片样式不随列数变，列数只决定网格列数与封面裁切与否。
 *
 * [onLongPress] 非空时长按弹放大预览（[ItemPreviewDialog]）；为空时长按无动作。
 */
enum class ItemCardLayout { GRID, LIST }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ItemCard(
    item: Item,
    progress: ReadingProgress?,
    collected: Boolean,
    layout: ItemCardLayout,
    onClick: () -> Unit,
    onToggleCollect: () -> Unit,
    subtitleOverride: String? = null,
    onLongPress: (() -> Unit)? = null,
) {
    GridCard(item, progress, collected, subtitleOverride, onClick, onToggleCollect, onLongPress, layout)
}

@androidx.compose.foundation.ExperimentalFoundationApi
@Composable
private fun GridCard(
    item: Item,
    progress: ReadingProgress?,
    collected: Boolean,
    subtitleOverride: String?,
    onClick: () -> Unit,
    onToggleCollect: () -> Unit,
    onLongPress: (() -> Unit)?,
    layout: ItemCardLayout,
) {
    Card(
        // 点击与长按共用一个手势检测器：Card 的 onClick 单独挂会和长按互相吞事件
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongPress ?: {},
        ),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column {
            // 图片贴边铺满：核心是让封面尽量大；
            // 单列一行一个、宽度大，裁切损失明显，改为不裁切（Fit 整张图显示，比例不合留白边）
            Box {
                Cover(
                    item,
                    Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                    if (layout == ItemCardLayout.LIST) ContentScale.Fit else ContentScale.Crop,
                )
                // 收藏星恒悬浮在封面右上角：不随 tags 有无消失（配置不返回 tag 时
                // 整块条件渲染会连星一起删掉）；36dp 圆底 + 6dp 四周留白 = 48dp 触摸区
                StarToggle(
                    collected = collected,
                    onToggle = onToggleCollect,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                // 配置返回的 tag 悬浮在封面左上角
                if (item.tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item.tags.take(3).forEach { tag ->
                            Text(
                                tag.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .background(Color(0xB3000000), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 0.dp, top = 1.dp, bottom = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF1A1A1A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).basicMarquee(),
                )
            }
            // 首页/收藏不显示进度副标题（只在历史页用传进来的时间）
            if (subtitleOverride != null) {
                Text(
                    subtitleOverride,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 3.dp),
                )
            }
        }
    }
}

/** 封面：有地址就真实加载，失败时给出「重新加载」 */
@Composable
private fun Cover(item: Item, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val cover = item.coverImg
    if (cover.isEmpty()) {
        CoverPlaceholder(item.title, modifier = modifier)
        return
    }
    // 重试计数作为 key：重建组件才会重新发起请求（同一 model 不会自动重试）
    var retryCount by remember(cover) { mutableIntStateOf(0) }
    androidx.compose.runtime.key(retryCount) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(cover)
                .setParameter("retry", retryCount, null)
                .build(),
            contentDescription = item.title,
            modifier = modifier,
            contentScale = contentScale,
            loading = { Box(modifier) { CoverPlaceholder(item.title, modifier = Modifier.fillMaxSize()) } },
            error = {
                Box(modifier) {
                    CoverPlaceholder(item.title, modifier = Modifier.fillMaxSize())
                    TextButton(
                        onClick = { retryCount += 1 },
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Text("重新加载", style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
        )
    }
}

@Composable
private fun StarToggle(
    collected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 点一下弹一下：收藏放大回弹，取消缩小回弹；减少动效开时直落目标态不弹
    val view = androidx.compose.ui.platform.LocalView.current
    val reduceMotion = rememberReduceMotion()
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(collected, reduceMotion) {
        if (reduceMotion) {
            bounce.snapTo(1f)
        } else if (collected) {
            bounce.animateTo(1.3f, androidx.compose.animation.core.tween(120))
            bounce.animateTo(1f, androidx.compose.animation.core.tween(180))
        } else {
            bounce.animateTo(0.8f, androidx.compose.animation.core.tween(90))
            bounce.animateTo(1f, androidx.compose.animation.core.tween(140))
        }
    }
    // 圆底颜色表达状态（主色=已收藏），星形实心/空心再表达一次：不只靠颜色（HIG · Accessibility）；
    // 星图标恒为白色：盖在半透明底上深浅图都读得清
    val back by androidx.compose.animation.animateColorAsState(
        targetValue = if (collected) MaterialTheme.colorScheme.primary else Color(0x66000000),
        animationSpec = androidx.compose.animation.core.tween(if (reduceMotion) 0 else 180),
        label = "starBack",
    )
    IconButton(
        // 收藏状态变更是「有后果的操作」：触觉用 confirm 语义（HIG · Playing haptics）
        onClick = {
            Haptics.confirm(view)
            onToggle()
        },
        // 36dp 圆底 + 6dp 留白凑 48dp 触摸区：悬浮在封面角上不占标题行高度，
        // 圆底比早期 48dp 版本收小一圈，星形与相邻控件（封面点击、左上角标签）间距仍够
        modifier = modifier
            .padding(6.dp)
            .size(36.dp)
            .background(back, RoundedCornerShape(50))
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            },
    ) {
        Icon(
            // 实心 / 空心两套图标：收藏=实心星，未收藏=空心星
            imageVector = if (collected) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = if (collected) "取消收藏" else "收藏",
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun describe(item: Item, progress: ReadingProgress?): String =
    progress?.let { describeProgress(it) } ?: readableType(item)

@Composable
fun CoverPlaceholder(title: String, modifier: Modifier = Modifier) {
    val palette = listOf(Color(0xFF5B7F95), Color(0xFF8A6E9B), Color(0xFF9B7E6E), Color(0xFF6E9B88))
    val tint = remember(title) {
        val hash = title.hashCode()
        palette[(if (hash < 0) -hash else hash) % palette.size]
    }
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(tint.copy(alpha = 0.85f), tint.copy(alpha = 0.45f))),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (title.isNotEmpty()) {
            Text(
                title.take(1),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun readableType(item: Item): String = when (item.type) {
    ItemType.COMIC -> "图集"
    ItemType.TEXT -> "文本"
    ItemType.VIDEO -> "视频"
    else -> "条目"
}

/**
 * 进度描述：文本按"章"，图集/视频按"页"。
 *
 * 文本的 `chapterCount` 常常未知（配置不返回章节总数），这时不显示分母，
 * 否则会出现"第 2 / 1 章"这种明显错误的文案。
 */
fun describeProgress(progress: ReadingProgress): String = when (progress.kind) {
    ReaderKind.TEXT ->
        if (progress.chapterCount > 0) {
            "读到第 ${progress.chapterIndex + 1} / ${progress.chapterCount} 章"
        } else {
            "读到第 ${progress.chapterIndex + 1} 章"
        }

    ReaderKind.IMAGE ->
        "读到第 ${(progress.chapterOffset + 1).coerceAtMost(progress.chapterCount.coerceAtLeast(1))} / " +
            "${progress.chapterCount.coerceAtLeast(1)} 页"

    ReaderKind.VIDEO -> "上次看到 ${progress.percent.toInt()}%"
}

/**
 * 长按放大预览（F02）：把卡片放大弹出来看封面与完整标题，
 * 保留卡片本身的白底圆角阴影；点卡片或点外面关闭。
 */
@Composable
fun ItemPreviewDialog(item: Item, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            onClick = onDismiss,
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth(0.86f),
        ) {
            // 预览里不裁切：整张图按完整比例放进 4:3 框（Fit），标题也不截断
            Cover(item, Modifier.fillMaxWidth().aspectRatio(4f / 3f), ContentScale.Fit)
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF1A1A1A),
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}

/** 空态占位（收藏/历史为空时） */
@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

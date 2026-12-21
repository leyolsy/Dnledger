package com.dnledger.dnledger.ui.components

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.ui.theme.AppSpacing
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion

@Composable
fun SkeletonLoader(
    modifier: Modifier = Modifier,
    borderRadius: Dp = AppSpacing.radiusSm,
) {
    val colorScheme = MaterialTheme.colorScheme
    val alpha = if (rememberReduceMotion()) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "skeletonPulse")
        val animated by transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = EaseInOut),
                repeatMode = RepeatMode.Restart,
            ),
            label = "skeletonAlpha",
        )
        animated
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(borderRadius))
            .background(colorScheme.surfaceContainerHighest.copy(alpha = alpha)),
    )
}

@Composable
fun StudentListSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 4.dp),
    ) {
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            borderRadius = 22.dp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            borderRadius = 14.dp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonLoader(modifier = Modifier.width(64.dp).height(30.dp), borderRadius = 99.dp)
            SkeletonLoader(modifier = Modifier.width(96.dp).height(30.dp), borderRadius = 99.dp)
            SkeletonLoader(modifier = Modifier.width(78.dp).height(30.dp), borderRadius = 99.dp)
        }
        Spacer(modifier = Modifier.height(20.dp))
        SkeletonLoader(modifier = Modifier.width(120.dp).height(14.dp))
        Spacer(modifier = Modifier.height(10.dp))
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp),
            borderRadius = 18.dp,
        )
    }
}

@Composable
fun PersonalListSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 8.dp),
    ) {
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            borderRadius = 22.dp,
        )
        Spacer(modifier = Modifier.height(20.dp))
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            borderRadius = 14.dp,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonLoader(
                modifier = Modifier
                    .width(120.dp)
                    .height(14.dp),
            )
            SkeletonLoader(
                modifier = Modifier
                    .width(68.dp)
                    .height(14.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            borderRadius = 18.dp,
        )
    }
}

@Composable
fun DashboardSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 8.dp),
    ) {
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            borderRadius = 22.dp,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonLoader(
                modifier = Modifier
                    .width(150.dp)
                    .height(14.dp),
            )
            SkeletonLoader(
                modifier = Modifier
                    .width(52.dp)
                    .height(14.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        SkeletonLoader(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp),
            borderRadius = 18.dp,
        )
        Spacer(modifier = Modifier.height(24.dp))
        SkeletonLoader(
            modifier = Modifier
                .width(136.dp)
                .height(14.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SkeletonLoader(
                modifier = Modifier
                    .weight(1f)
                    .height(126.dp),
                borderRadius = 18.dp,
            )
            SkeletonLoader(
                modifier = Modifier
                    .width(96.dp)
                    .height(126.dp),
                borderRadius = 18.dp,
            )
        }
    }
}

@Composable
fun TransactionListSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.sm),
    ) {
        repeat(6) { index ->
            if (index > 0) {
                HorizontalDivider()
            }
            Row(
                modifier = Modifier.padding(vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonLoader(
                    modifier = Modifier.size(36.dp),
                    borderRadius = spacing.radiusFull,
                )
                Spacer(modifier = Modifier.width(spacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonLoader(
                        modifier = Modifier
                            .width(80.dp)
                            .height(12.dp),
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    SkeletonLoader(
                        modifier = Modifier
                            .width(140.dp)
                            .height(12.dp),
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    SkeletonLoader(
                        modifier = Modifier
                            .width(60.dp)
                            .height(10.dp),
                    )
                }
                Spacer(modifier = Modifier.width(spacing.sm))
                SkeletonLoader(
                    modifier = Modifier
                        .width(64.dp)
                        .height(16.dp),
                )
            }
        }
    }
}

package com.ghtowing.tracker.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghtowing.tracker.R
import com.ghtowing.tracker.ui.theme.AccentBlue
import com.ghtowing.tracker.ui.theme.MooredGreenDark

@Composable
fun BrandedSplashScreen(modifier: Modifier = Modifier) {
  val transition = rememberInfiniteTransition(label = "splashRadar")
  val ring1 by transition.animateFloat(
    initialValue = 0.52f,
    targetValue = 1.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(1600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "ring1",
  )
  val ring2 by transition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(1600, delayMillis = 550, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "ring2",
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF000000)),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(24.dp),
    ) {
      // Radar pulse rings behind the official G&H Towing flag logo
      Box(
        modifier = Modifier.size(220.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val maxR = size.minDimension / 2f
          drawCircle(
            color = AccentBlue.copy(alpha = (1.25f - ring1).coerceIn(0f, 0.45f)),
            radius = maxR * ring1.coerceAtMost(1f),
            style = Stroke(width = 2.dp.toPx()),
          )
          drawCircle(
            color = MooredGreenDark.copy(alpha = (1.15f - ring2).coerceIn(0f, 0.35f)),
            radius = maxR * ring2.coerceAtMost(1f),
            style = Stroke(width = 1.5.dp.toPx()),
          )
        }

        Surface(
          color = Color.White,
          shape = RoundedCornerShape(24.dp),
          shadowElevation = 10.dp,
          modifier = Modifier.size(width = 168.dp, height = 128.dp),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(id = R.drawable.gh_official_logo),
              contentDescription = "G&H Towing Official Logo",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }

      Spacer(Modifier.height(24.dp))

      Surface(
        color = Color(0xFF0A1929),
        shape = RoundedCornerShape(999.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(9.dp)
              .clip(CircleShape)
              .background(MooredGreenDark),
          )
          Spacer(Modifier.width(9.dp))
          Text(
            text = "LIVE FLEET TRACKER",
            color = AccentBlue,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.8.sp,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      Text(
        text = "Texas Gulf Coast Tugboat Tracking & Maintenance",
        color = Color(0xFF8B95A5),
        fontSize = 12.5.sp,
      )
    }
  }
}

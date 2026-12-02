package br.com.arquivosacessiveis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

@Composable
fun ComposeHomeBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0C234B), Color(0xFF205BB1))
                    )
                )
                .padding(horizontal = 22.dp, vertical = 24.dp)
        ) {
            Text(
                text = "SUA EXPERIÊNCIA ANDROID",
                color = Color(0xFFBED8FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tudo no seu alcance.",
                modifier = Modifier.semantics { heading() },
                color = Color.White,
                fontSize = 27.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Um início organizado, com atalhos claros e controles preparados para navegação acessível.",
                color = Color(0xFFE5EEFF),
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }
    }
}

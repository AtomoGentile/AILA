package circolareplus.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.data.remote.dto.AcaExperienceDto

private val HeroNothingBrush = SolidColor(Color(0xFF181818))
private val HeroBgStart = Color(0xFF10172C)
private val HeroBgEnd = Color(0xFF17203B)
private val HeroLabelColor = Color(0xFFBECCFF)
private val HeroSubtitleColor = Color(0xFFD3DDF7)
private val HeroVideoColor = Color(0xFFD8DFFF)
private val HeroRingFactors = floatArrayOf(0.32f, 0.49f, 0.67f)
private val HeroButtonInk = Color(0xFF17203B)
private val HeroShape = RoundedCornerShape(28.dp)

/** Distinctive release landmark. The optional owner-produced film is never autoplayed. */
@Composable fun NewAilaHomeHero(experience:AcaExperienceDto,onOpenAca:()->Unit,onOpenForum:()->Unit,modifier:Modifier=Modifier){
 val uri=LocalUriHandler.current
 val primary = AppTheme.PrimaryBlue
 Box(modifier.fillMaxWidth().clip(HeroShape)
  .background(if (AppTheme.isNothing) HeroNothingBrush else Brush.linearGradient(listOf(HeroBgStart,AppTheme.AccentDeep,HeroBgEnd)))) {
  Spacer(Modifier.matchParentSize().drawWithCache {
   val center = Offset(size.width * 0.9f, size.height * 0.18f)
   val stroke = Stroke(1.dp.toPx())
   val rings = Array(HeroRingFactors.size) { i ->
    Triple(primary.copy(alpha = 0.18f - i * 0.035f), size.width * HeroRingFactors[i], stroke)
   }
   onDrawBehind {
    for ((ringColor, radius, ringStroke) in rings) {
     drawCircle(ringColor, radius, center, style = ringStroke)
    }
   }
  })
  Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
    Text("LA NUOVA AILA",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=HeroLabelColor)
    AilaAssistantMark(modifier=Modifier.size(38.dp))
   }
   Text(experience.title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,color=Color.White)
   Text("Un assistente che conosce il contesto. Una classe che si aiuta.",style=MaterialTheme.typography.bodyLarge,color=HeroSubtitleColor)
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    circolareplus.design.AilaActionButton(onClick=onOpenAca,colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=HeroButtonInk)){Text("Scopri ACA")}
    circolareplus.design.AilaTextButton(onClick=onOpenForum,colors=ButtonDefaults.textButtonColors(contentColor=Color.White)){Text("Revisione tra pere")}
   }
   val policy = circolareplus.ai.AcaPolicyState.preferences
   if(policy.aiEnabled && policy.acaEnabled && policy.holdToOpen)
    Text("Tieni premuto per 2 secondi in un’area libera per aprire ACA.",style=MaterialTheme.typography.bodySmall,color=HeroSubtitleColor)
   experience.videoUrl?.let{url->circolareplus.design.AilaTextButton(onClick={uri.openUri(url)},colors=ButtonDefaults.textButtonColors(contentColor=HeroVideoColor)){Text("▶  Guarda il video")}}
  }
 }
}

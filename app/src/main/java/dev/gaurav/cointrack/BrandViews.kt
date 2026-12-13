package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable fun MerchantIcon(name: String, category: String, size: Int = 42) {
    val merchant = merchantBrand(name)
    if (merchant == null) return Badge(category)
    Box(Modifier.size(size.dp)) {
        Image(painterResource(merchant.logo),null,Modifier.fillMaxSize().clip(CircleShape))
        if (merchant.name == "Amazon Now") {
            Box(Modifier.align(Alignment.BottomEnd).background(Color(0xff143d48),CircleShape).padding(3.dp)) {
                Glyph(R.drawable.ic_zap,12,Color(0xfffbd776))
            }
        }
    }
}

@Composable fun SourceIcon(product: Product?, card: Boolean, size: Int = 54) {
    val h = (size * .63f).dp
    Box(Modifier.size(size.dp,h),contentAlignment = Alignment.Center) {
        if (product == null) {
            Box(Modifier.size(if(card) size.dp else h,h).background(colors.soft,
                if(card) RoundedCornerShape(6.dp) else CircleShape),contentAlignment=Alignment.Center) {
                Glyph(if(card) R.drawable.ic_credit_card else R.drawable.ic_landmark,20,colors.accent)
            }
        } else if (product in banks) {
            Image(painterResource(product.image),null,Modifier.size(h).clip(CircleShape)
                .background(Color.White).border(1.dp,Color(0x16000000),CircleShape)
                .padding(when(product.key) { "hdfc" -> 5.dp; "axis" -> 6.dp; else -> 2.dp }))
        } else {
            Image(painterResource(product.image),null,Modifier.fillMaxSize().clip(RoundedCornerShape((size*.1f).dp))
                .background(if(product.key == "amazon") Color.Black else Color.Transparent),
                contentScale=if(product.key == "amazon") ContentScale.Crop else ContentScale.Fit)
        }
    }
}

@Composable fun AddSourceButton(label: String = "Add", action: () -> Unit) {
    Row(Modifier.heightIn(min=48.dp).clip(CircleShape).clickable(
        role=androidx.compose.ui.semantics.Role.Button,onClickLabel="Add bank or card",onClick=action),
        verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.background(colors.soft,CircleShape).padding(horizontal=13.dp,vertical=9.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            Glyph(R.drawable.ic_plus,18,colors.accent)
            Label(label,15,colors.accent,700)
        }
    }
}

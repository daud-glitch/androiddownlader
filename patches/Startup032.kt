package com.ddownloader.app
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable internal fun StartupScreen032(){
    val dark=isSystemInDarkTheme()
    MaterialTheme(colorScheme=if(dark)darkColorScheme(surface=Color(0xFF0A101B)) else lightColorScheme(surface=Color(0xFFF5F6FC))){
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){
            Column(Modifier.fillMaxSize().systemBarsPadding(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                Image(painterResource(R.drawable.dd_brand_original),contentDescription="DDownloader logo",modifier=Modifier.size(108.dp))
                Spacer(Modifier.height(16.dp))
                Text("DDownloader",style=MaterialTheme.typography.headlineSmall)
                Text("by Muhammad Daud",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

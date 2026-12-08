from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a=s.index('@Composable private fun TransferCard(')
b=s.index('@Composable private fun CompletedFiles(',a)
card=s[a:b]
card=card.replace('Text(t.name, style = MaterialTheme.typography.titleMedium)','Text(t.name, style = MaterialTheme.typography.titleMedium,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)')
card=card.replace('if(t.total>0)ProgressRing(VisualRules.fraction(t.bytes,t.total))','TransferDetails(t)')
card=card.replace('if(t.actualHash.isNotBlank()) Text("SHA-256: ${t.actualHash}",style=MaterialTheme.typography.bodySmall);','')
card=card.replace('        Text("Priority: "+listOf("Low","Normal","High")[t.priority.coerceIn(0,2)])','')
assert 'ExportCompletedTransfer(t)' in card
card=card.replace('ExportCompletedTransfer(t)','CompletedActions(t)')
card=card.replace('Card(Modifier.fillMaxWidth())','Card(Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp))',1)
card=card.replace('if(t.state=="Failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary','when(t.state){"Failed"->MaterialTheme.colorScheme.error;"Completed"->androidx.compose.ui.graphics.Color(0xFF059669);"Paused"->androidx.compose.ui.graphics.Color(0xFFD97706);else->MaterialTheme.colorScheme.primary}')
s=s[:a]+card+s[b:];p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 35' in s;p.write_text(s.replace('versionCode = 35','versionCode = 36').replace('versionName = "0.9.15.2"','versionName = "0.9.15.3"'))

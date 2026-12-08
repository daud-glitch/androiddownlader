package com.ddownloader.app
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
internal object SettingsMenu031 {
    fun label(name:String)=when(name){
        "Downloads"->"Download settings"
        "Storage"->"File manager & storage"
        "Notifications"->"Notifications & widgets"
        "Privacy and backup"->"Privacy"
        "Advanced"->"Diagnostics"
        else->name
    }
    fun icon(name:String):ImageVector=when(name){
        "Appearance"->Icons.Default.Palette
        "Navigation"->Icons.Default.Menu
        "Downloads"->Icons.Default.Download
        "Network"->Icons.Default.Wifi
        "Scheduler"->Icons.Default.Schedule
        "Torrents"->Icons.Default.Hub
        "Browser"->Icons.Default.Language
        "Storage"->Icons.Default.Folder
        "Media & Conversion"->Icons.Default.Movie
        "Media Player"->Icons.Default.PlayArrow
        "Notifications"->Icons.Default.Notifications
        "Performance"->Icons.Default.Speed
        "Privacy and backup"->Icons.Default.Security
        "Backup & Restore"->Icons.Default.Backup
        "Advanced"->Icons.Default.Build
        "About"->Icons.Default.Info
        else->Icons.Default.Settings
    }
}

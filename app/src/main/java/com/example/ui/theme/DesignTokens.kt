package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Shared 4dp / 8dp spacing system. */
object FmSpacing {
    val Xxs = 4.dp
    val Xs = 8.dp
    val Sm = 12.dp
    val Md = 16.dp
    val Lg = 20.dp
    val Xl = 24.dp
    val Xxl = 32.dp
    val Xxxl = 48.dp
    val ScreenHorizontal = 20.dp
    val TouchTarget = 48.dp
}

/** Shared corner radius tokens. */
object FmRadius {
    val Small = 8.dp
    val Input = 12.dp
    val Button = 12.dp
    val Card = 16.dp
    val Dialog = 20.dp
    val Sheet = 24.dp
    val Pill = 999.dp
}

val FmShapes = Shapes(
    small = RoundedCornerShape(FmRadius.Small),
    medium = RoundedCornerShape(FmRadius.Input),
    large = RoundedCornerShape(FmRadius.Card),
    extraLarge = RoundedCornerShape(FmRadius.Sheet)
)

/** Shared restrained motion tokens tailored to a quiet luxury journal. */
object FmMotion {
    const val FastMs = 160
    const val NormalMs = 260
    const val SlowMs = 420
    const val RevealMs = 560

    val EaseOutElegant = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> pressSpring() = spring<T>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> smoothTween(durationMs: Int = NormalMs) = tween<T>(
        durationMillis = durationMs,
        easing = EaseOutElegant
    )
}

/** Centralized Material Symbols icon registry ensuring consistent stroke and proportions. */
object FmIcons {
    val Home = Icons.Outlined.Home
    val HomeFilled = Icons.Filled.Home
    val Messages = Icons.Outlined.Mail
    val MessagesFilled = Icons.Filled.Mail
    val Timeline = Icons.Outlined.Timeline
    val TimelineFilled = Icons.Filled.Timeline
    val Statistics = Icons.Outlined.BarChart
    val StatisticsFilled = Icons.Filled.BarChart
    val Settings = Icons.Outlined.Settings
    val SettingsFilled = Icons.Filled.Settings

    val Back = Icons.AutoMirrored.Outlined.ArrowBack
    val Forward = Icons.AutoMirrored.Outlined.ArrowForward
    val Send = Icons.AutoMirrored.Outlined.Send
    val Logout = Icons.AutoMirrored.Outlined.Logout
    val ChevronLeft = Icons.Outlined.ChevronLeft
    val ChevronRight = Icons.Outlined.ChevronRight

    val Add = Icons.Outlined.Add
    val Edit = Icons.Outlined.Edit
    val Delete = Icons.Outlined.DeleteOutline
    val Close = Icons.Outlined.Close
    val Search = Icons.Outlined.Search
    val Filter = Icons.Outlined.FilterList
    val More = Icons.Outlined.MoreVert
    val ExpandMore = Icons.Outlined.ExpandMore
    val ExpandLess = Icons.Outlined.ExpandLess
    val Refresh = Icons.Outlined.Refresh

    val Mic = Icons.Outlined.Mic
    val MicFilled = Icons.Filled.Mic
    val Play = Icons.Filled.PlayArrow
    val Pause = Icons.Filled.Pause
    val Stop = Icons.Outlined.Stop
    val Waveform = Icons.Outlined.GraphicEq

    val Calendar = Icons.Outlined.CalendarMonth
    val Schedule = Icons.Outlined.Schedule
    val Lock = Icons.Outlined.Lock
    val LockFilled = Icons.Filled.Lock
    val LockOpen = Icons.Outlined.LockOpen
    val Draft = Icons.Outlined.Drafts
    val Delivered = Icons.Outlined.MarkEmailRead
    val Archive = Icons.Outlined.Inventory2
    val Check = Icons.Filled.CheckCircle

    val Visibility = Icons.Outlined.Visibility
    val VisibilityOff = Icons.Outlined.VisibilityOff
    val Person = Icons.Outlined.Person
    val Family = Icons.Outlined.Group
    val PersonAdd = Icons.Outlined.PersonAdd
    val SwitchAccount = Icons.Outlined.SwapHoriz
    val Language = Icons.Outlined.Language
    val Notifications = Icons.Outlined.Notifications
    val GoldenRain = Icons.Outlined.AutoAwesome
    val Theme = Icons.Outlined.DarkMode
    val Tune = Icons.Outlined.Tune
    val Offline = Icons.Outlined.CloudOff
    val CloudUpload = Icons.Outlined.CloudUpload
    val Restore = Icons.Outlined.Restore
    val AlternateEmail = Icons.Outlined.AlternateEmail
    val Phone = Icons.Outlined.PhoneAndroid
    val Chat = Icons.Outlined.ChatBubbleOutline
    val Wifi = Icons.Outlined.Wifi
    val Encryption = Icons.Outlined.EnhancedEncryption
    val Fingerprint = Icons.Outlined.Fingerprint
    val Key = Icons.Outlined.Key
    val PhotoCamera = Icons.Outlined.PhotoCamera
    val Warning = Icons.Outlined.WarningAmber
    val SystemUpdate = Icons.Outlined.SystemUpdate
    val Download = Icons.Outlined.Download
    val TextFields = Icons.Outlined.TextFields
}

package com.example.core.localization

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val nativeName: String) {
    EN("en", "English"),
    AR("ar", "العربية");

    val isRtl: Boolean get() = this == AR
}

/**
 * Complete bilingual localization table for FutureMe (English & Arabic).
 * All user-facing text resolves through this table so switching language updates the entire UI
 * alongside LayoutDirection (LTR/RTL).
 */
class AppStrings(
    val language: AppLanguage,
    // Brand
    val appName: String,
    val tagline: String,
    val localDemoBadge: String,
    // Navigation
    val navHome: String,
    val navMessages: String,
    val navTimeline: String,
    val navStats: String,
    val navSettings: String,
    // Common actions
    val next: String,
    val previous: String,
    val skip: String,
    val getStarted: String,
    val back: String,
    val cancel: String,
    val save: String,
    val confirm: String,
    val delete: String,
    val edit: String,
    val preview: String,
    val close: String,
    val clear: String,
    val done: String,
    val viewAll: String,
    val discard: String,
    val keepEditing: String,
    val saveAsDraft: String,
    val retry: String,
    val simulatedNotice: String,
    // Onboarding
    val onboard1Title: String,
    val onboard1Body: String,
    val onboard2Title: String,
    val onboard2Body: String,
    val onboard3Title: String,
    val onboard3Body: String,
    // Login
    val loginWelcome: String,
    val loginSubtitle: String,
    val usernameLabel: String,
    val usernamePlaceholder: String,
    val passwordLabel: String,
    val passwordPlaceholder: String,
    val showPassword: String,
    val hidePassword: String,
    val loginButton: String,
    val loginErrorEmpty: String,
    val loginErrorInvalid: String,
    val loginDemoAccountsTitle: String,
    val loginDemoHint: String,
    val loginSimulationNote: String,
    // Home
    val greetingMorning: String,
    val greetingAfternoon: String,
    val greetingEvening: String,
    val homeHeroPromptLead: String,
    val homeHeroPromptHighlight: String,
    val homeHeroPromptSub: String,
    val featuredLabel: String,
    val newMessage: String,
    val recordVoice: String,
    val upcomingTitle: String,
    val homeEmptyTitle: String,
    val homeEmptyBody: String,
    val homeEmptyAction: String,
    val sealedUntil: (String) -> String,
    val deliveredOn: (String) -> String,
    val draftLabel: String,
    val daysRemaining: (Long) -> String,
    val today: String,
    val personalNote: String,
    val toRecipient: (String) -> String,
    // Composer
    val composerNewTitle: String,
    val composerEditTitle: String,
    val messageTitleLabel: String,
    val messageTitlePlaceholder: String,
    val messageContentLabel: String,
    val messageContentPlaceholder: String,
    val recipientLabel: String,
    val recipientSelf: String,
    val deliveryDateLabel: String,
    val deliveryTimeLabel: String,
    val scheduleButton: String,
    val saveDraftButton: String,
    val composerErrorContent: String,
    val composerErrorDate: String,
    val unsavedTitle: String,
    val unsavedBody: String,
    val savedSuccessTitle: String,
    val savedSuccessBody: (String) -> String,
    val draftSavedToast: String,
    val returnHome: String,
    val charCount: (Int) -> String,
    // Voice recording
    val voiceTitle: String,
    val voiceIdleStatus: String,
    val voiceRecordingStatus: String,
    val voicePausedStatus: String,
    val voicePreviewStatus: String,
    val voiceSavedStatus: String,
    val voiceStart: String,
    val voicePause: String,
    val voiceResume: String,
    val voiceStop: String,
    val voicePlay: String,
    val voiceSave: String,
    val voiceDeleteConfirmTitle: String,
    val voiceDeleteConfirmBody: String,
    val voiceSimulatedBanner: String,
    val voiceRealBanner: String,
    val voicePermissionDenied: String,
    val voiceUseSimulated: String,
    val voiceGrantPermission: String,
    val voiceTitlePlaceholder: String,
    val voiceSlideToCancel: String,
    val voiceLockedLabel: String,
    val voicePermissionShort: String,
    val voiceMicUnavailable: String,
    // Message library
    val libraryTitle: String,
    val searchPlaceholder: String,
    val tabAll: String,
    val tabUpcoming: String,
    val tabDelivered: String,
    val tabDrafts: String,
    val filterAllTypes: String,
    val filterText: String,
    val filterVoice: String,
    val sortSoonest: String,
    val sortLatest: String,
    val emptyUpcomingTitle: String,
    val emptyUpcomingBody: String,
    val emptyDeliveredTitle: String,
    val emptyDeliveredBody: String,
    val emptyDraftsTitle: String,
    val emptyDraftsBody: String,
    val emptySearchTitle: String,
    val emptySearchBody: String,
    val deleteMessageTitle: String,
    val deleteMessageBody: String,
    val deletedToast: String,
    val typeText: String,
    val typeVoice: String,
    val statusUpcoming: String,
    val statusDelivered: String,
    val statusDraft: String,
    // Message details
    val detailsTitle: String,
    val lockedTitle: String,
    val lockedBody: (String) -> String,
    val writtenOn: (String) -> String,
    val audioPlaybackTitle: String,
    val simulatedPlaybackNote: String,
    val recipientPrefix: String,
    val voiceDuration: (String) -> String,
    // Timeline
    val timelineTitle: String,
    val timelineSubtitle: String,
    val sectionPast: String,
    val sectionPresent: String,
    val sectionFuture: String,
    val timelineEmptyTitle: String,
    val timelineEmptyBody: String,
    // Statistics
    val statsTitle: String,
    val statsSubtitle: String,
    val statTotalMessages: String,
    val statVoiceRecordings: String,
    val statMemories: String,
    val statUpcoming: String,
    val statDelivered: String,
    val statDrafts: String,
    val rangeAllTime: String,
    val rangeYear: String,
    val rangeQuarter: String,
    val statsBreakdownTitle: String,
    val statsCadenceTitle: String,
    val statsLocalNote: String,
    // Family
    val familyTitle: String,
    val familySubtitle: String,
    val activeMemberBadge: String,
    val inactiveMemberBadge: String,
    val addMember: String,
    val editMember: String,
    val switchAccount: String,
    val deactivateMember: String,
    val reactivateMember: String,
    val memberDisplayName: String,
    val memberUsername: String,
    val memberPassword: String,
    val memberRelation: String,
    val deactivateTitle: (String) -> String,
    val deactivateBody: String,
    val switchedToast: (String) -> String,
    val memberCreatedToast: String,
    val memberUpdatedToast: String,
    val memberErrorFields: String,
    val memberErrorDuplicate: String,
    val familyPrivacyNote: String,
    // Settings
    val settingsTitle: String,
    val sectionAccount: String,
    val sectionAppearance: String,
    val sectionAnimation: String,
    val sectionLanguage: String,
    val sectionNotifications: String,
    val sectionConnection: String,
    val darkAppearanceLabel: String,
    val darkAppearanceDesc: String,
    val goldAccentLabel: String,
    val goldAccentDesc: String,
    val themeBlackGold: String,
    val themeBlackGoldDesc: String,
    val themeWhiteGold: String,
    val themeWhiteGoldDesc: String,
    val themeSilverBlack: String,
    val themeSilverBlackDesc: String,
    val themeWhiteSilver: String,
    val themeWhiteSilverDesc: String,
    val goldenRainLabel: String,
    val goldenRainDesc: String,
    val animationIntensityLabel: String,
    val intensitySubtle: String,
    val intensityBalanced: String,
    val intensityExpressive: String,
    val reducedMotionLabel: String,
    val reducedMotionDesc: String,
    val notificationsLabel: String,
    val notificationsDesc: String,
    val upcomingAlertsLabel: String,
    val upcomingAlertsDesc: String,
    val connectionLabel: String,
    val connectionOfflineValue: String,
    val syncStatusLabel: String,
    val syncPendingValue: String,
    val manageFamily: String,
    val signOut: String,
    val signOutTitle: String,
    val signOutBody: String,
    // Vault (Hidden Sealed Envelopes)
    val vaultTitle: String,
    /** Sealed capsules still counting down, and delivered ones waiting to be opened. */
    val vaultSubtitleCount: (sealed: Int, ready: Int) -> String,
    val vaultEmptyTitle: String,
    val vaultEmptyBody: String,
    val vaultSealedNoteLabel: String,
    val vaultSealedVoiceLabel: String,
    val vaultSentOnLabel: (String) -> String,
    val vaultOpensOnLabel: (String) -> String,
    val vaultReadyToOpen: String,
    val vaultTapToHide: String,
    val vaultDeleteTitle: String,
    val vaultDeleteBody: String,
    val vaultVoicePlayError: String,
    val vaultVoiceStillSending: String,
    val vaultVoiceUnavailable: String,
    val vaultSealedToast: String,
    // Months & weekdays
    val months: List<String>,
    val weekdaysShort: List<String>
) {
    // Kept outside the primary constructor to stay well under the DEX 255-register method limit.
    val vaultHoldToDeleteHint: String
        get() = if (language == AppLanguage.AR) "اضغط مطوّلاً للحذف" else "Hold to delete"

    val vaultDeleteAuthTitle: String
        get() = if (language == AppLanguage.AR) "تأكيد الهوية للحذف" else "Verify to delete"

    val vaultDeleteAuthSubtitle: String
        get() = if (language == AppLanguage.AR) {
            "استخدم البصمة أو كلمة المرور لحذف هذه الرسالة نهائياً."
        } else {
            "Use fingerprint or password to permanently remove this message."
        }

    val vaultDeleteAuthFailed: String
        get() = if (language == AppLanguage.AR) {
            "تم إلغاء التحقق — الرسالة ما زالت محفوظة"
        } else {
            "Verification cancelled — message kept safe"
        }

    val vaultDeleteAuthUnavailableBody: String
        get() = if (language == AppLanguage.AR) {
            "لا توجد بصمة أو كلمة مرور مفعّلة على هذا الجهاز. أكّد أدناه لحذف هذه الرسالة نهائياً."
        } else {
            "No fingerprint or screen lock is set on this device. Confirm below to permanently delete this message."
        }

    val vaultConfirmDeleteAction: String
        get() = if (language == AppLanguage.AR) "حذف نهائي" else "Delete permanently"

    // Delivery Channels (Contact methods for FutureMe capsules)
    val sectionDelivery: String
        get() = if (language == AppLanguage.AR) "طرق الاستلام" else "Delivery Channels"

    val deliverySubtitle: String
        get() = if (language == AppLanguage.AR) {
            "احفظ قنوات تواصلك لتصلك رسائلك المستقبلية حتى لو غيّرت جهازك."
        } else {
            "Save where your future capsules should reach you even if you switch phones."
        }

    val deliverySummaryEmpty: String
        get() = if (language == AppLanguage.AR) "غير مضبوطة" else "Not set"

    val deliveryEmailLabel: String
        get() = if (language == AppLanguage.AR) "البريد الإلكتروني" else "Email address"

    val deliveryEmailHint: String
        get() = "name@example.com"

    val deliveryWhatsappLabel: String
        get() = if (language == AppLanguage.AR) "رقم الموبايل / واتساب" else "Mobile / WhatsApp"

    val deliveryWhatsappHint: String
        get() = "+20 100 000 0000"

    val deliveryTelegramLabel: String
        get() = if (language == AppLanguage.AR) "حساب تليجرام" else "Telegram username"

    val deliveryTelegramHint: String
        get() = "@username"

    val deliveryChannelEmail: String
        get() = if (language == AppLanguage.AR) "إيميل" else "Email"

    val deliveryChannelWhatsapp: String
        get() = if (language == AppLanguage.AR) "واتساب" else "WhatsApp"

    val deliveryChannelTelegram: String
        get() = if (language == AppLanguage.AR) "تليجرام" else "Telegram"

    val deliveryPrimaryLabel: String
        get() = if (language == AppLanguage.AR) "القناة الأساسية للاستلام" else "Primary delivery channel"

    val deliveryFallbackLabel: String
        get() = if (language == AppLanguage.AR) "إرسال احتياطي عبر القنوات الأخرى" else "Fallback to other channels"

    val deliveryFallbackDesc: String
        get() = if (language == AppLanguage.AR) {
            "إذا تعذر الوصول للقناة الأساسية تُستخدم قناة بديلة محفوظة."
        } else {
            "If the primary channel fails, try your other saved channels."
        }

    val deliverySaveButton: String
        get() = if (language == AppLanguage.AR) "حفظ طرق الاستلام" else "Save Channels"

    val deliverySavedFeedback: String
        get() = if (language == AppLanguage.AR) "تم حفظ طرق الاستلام" else "Delivery channels saved"

    val deliveryFrontendNote: String
        get() = if (language == AppLanguage.AR) {
            "تُستخدم هذه القنوات لإرسال رسائلك المجدولة عند الربط بالخادم."
        } else {
            "Used to deliver your scheduled capsules once connected to your server."
        }

    val deliveryStatusReady: String
        get() = if (language == AppLanguage.AR) "جاهز" else "Ready"

    val deliveryInvalidEmail: String
        get() = if (language == AppLanguage.AR) "أدخل بريداً إلكترونياً صحيحاً" else "Enter a valid email address"

    val deliveryInvalidPhone: String
        get() = if (language == AppLanguage.AR) "أدخل رقم واتساب صحيح مع كود الدولة" else "Enter a valid phone number"

    val deliveryInvalidTelegram: String
        get() = if (language == AppLanguage.AR) "أدخل اسم مستخدم تليجرام صحيح" else "Enter a valid Telegram handle"

    // Account Cloud Backup
    val sectionBackup: String
        get() = if (language == AppLanguage.AR) "النسخ الاحتياطي" else "Cloud Backup"

    val backupNever: String
        get() = if (language == AppLanguage.AR) "لم يتم النسخ بعد" else "Never"

    val backupLastLabel: String
        get() = if (language == AppLanguage.AR) "آخر نسخة احتياطية" else "Last backup"

    val backupItemsLabel: String
        get() = if (language == AppLanguage.AR) "الكبسولات" else "Capsules"

    val backupSizeLabel: String
        get() = if (language == AppLanguage.AR) "الحجم التقديري" else "Estimated size"

    val backupAccountLabel: String
        get() = if (language == AppLanguage.AR) "حساب جوجل للنسخ الاحتياطي" else "Google Account"

    val backupAccountUnlinked: String
        get() = if (language == AppLanguage.AR) "اضغط لاختيار حساب جوجل" else "Tap to choose a Google account"

    val backupNowButton: String
        get() = if (language == AppLanguage.AR) "نسخ احتياطي الآن" else "Back up now"

    val backupInProgress: String
        get() = if (language == AppLanguage.AR) "جارٍ النسخ الاحتياطي…" else "Backing up…"

    val backupDoneFeedback: String
        get() = if (language == AppLanguage.AR) "تم النسخ الاحتياطي بنجاح" else "Backup completed"

    val backupRestoreButton: String
        get() = if (language == AppLanguage.AR) "استعادة" else "Restore"

    val backupRestoreTitle: String
        get() = if (language == AppLanguage.AR) "استعادة النسخة الاحتياطية" else "Restore cloud backup"

    val backupRestoreBody: String
        get() = if (language == AppLanguage.AR) {
            "تُستعاد تفضيلاتك وإعداداتك ومسارات رسائلك تلقائياً عبر النسخ الاحتياطي لحساب جوجل، وعند الاتصال بالسيرفر يتم تنزيل ومزامنة كبسولاتك النصية والصوتية المشفرة."
        } else {
            "Preferences, settings, drafts, and message paths are backed up via Google Auto Backup, while Futurity server sync restores all encrypted text and voice capsules."
        }

    val backupGooglePickerUnavailableTitle: String
        get() = if (language == AppLanguage.AR) "اختيار حساب جوجل" else "Google Account Picker"

    val backupGooglePickerUnavailableBody: String
        get() = if (language == AppLanguage.AR) {
            "تعذر فتح نافذة اختيار حساب جوجل على هذا الجهاز أو المحاكي. تأكد من تفعيل خدمات جوجل على الهاتف."
        } else {
            "Could not open the system Google account chooser on this device or emulator. Ensure Google Play services is available."
        }

    val backupFrequencyLabel: String
        get() = if (language == AppLanguage.AR) "النسخ الاحتياطي التلقائي" else "Auto backup frequency"

    val backupFreqOff: String
        get() = if (language == AppLanguage.AR) "إيقاف" else "Off"

    val backupFreqDaily: String
        get() = if (language == AppLanguage.AR) "يومياً" else "Daily"

    val backupFreqWeekly: String
        get() = if (language == AppLanguage.AR) "أسبوعياً" else "Weekly"

    val backupFreqMonthly: String
        get() = if (language == AppLanguage.AR) "شهرياً" else "Monthly"

    val backupFrontendNote: String
        get() = if (language == AppLanguage.AR) {
            "تُحفظ الرسائل المشفرة على السيرفر، وتُنسخ التفضيلات ومسارات الرسائل تلقائياً مع حساب جوجل."
        } else {
            "Encrypted capsules sync with Futurity server; preferences and message paths are included in Google Auto Backup."
        }

    val sectionAppearanceAndMotion: String
        get() = if (language == AppLanguage.AR) "المظهر والحركة" else "Appearance & Motion"

    val appearanceRainOffShort: String
        get() = if (language == AppLanguage.AR) "بدون مطر" else "Rain off"

    // Account Panel (Single-user Identity, Stats, Auth Link, Security, Danger Zone)
    val accountDefaultName: String
        get() = if (language == AppLanguage.AR) "أنا في المستقبل" else "Future Traveler"

    val accountFutureMottoPlaceholder: String
        get() = if (language == AppLanguage.AR) {
            "أضف جملة أو تذكيراً قصيراً لنفسك في المستقبل…"
        } else {
            "Add a short note or promise to your future self…"
        }

    val accountEditProfile: String
        get() = if (language == AppLanguage.AR) "تعديل الملف الشخصي" else "Edit Profile"

    val accountNameField: String
        get() = if (language == AppLanguage.AR) "الاسم المعروض" else "Display name"

    val accountUsernameField: String
        get() = if (language == AppLanguage.AR) "اسم المستخدم" else "Username"

    val accountBioField: String
        get() = if (language == AppLanguage.AR) "رسالة قصيرة لنفسك المستقبلية" else "Note to future self"

    val accountRemovePhoto: String
        get() = if (language == AppLanguage.AR) "إزالة الصورة" else "Remove photo"

    val accountSavedFeedback: String
        get() = if (language == AppLanguage.AR) "تم تحديث بيانات الحساب" else "Profile updated"

    val accountStatsTotal: String
        get() = if (language == AppLanguage.AR) "الكبسولات" else "Capsules"

    val accountStatsSealed: String
        get() = if (language == AppLanguage.AR) "مقفولة" else "Sealed"

    val accountStatsOpened: String
        get() = if (language == AppLanguage.AR) "مفتوحة" else "Opened"

    val accountStatsVoice: String
        get() = if (language == AppLanguage.AR) "صوتية" else "Voice"

    val accountLinkSectionTitle: String
        get() = if (language == AppLanguage.AR) "ربط الحساب" else "Account Connection"

    val accountLocalModeNotice: String
        get() = if (language == AppLanguage.AR) {
            "رسائلك محفوظة بأمان على جهازك — اربط حساباً للمزامنة السحابية."
        } else {
            "Your capsules are stored safely on this device — link an account to sync."
        }

    val accountSignInGoogle: String
        get() = if (language == AppLanguage.AR) "المتابعة بحساب جوجل" else "Continue with Google"

    val accountSignInEmail: String
        get() = if (language == AppLanguage.AR) "دخول بالبريد" else "Email"

    val accountSignOutButton: String
        get() = if (language == AppLanguage.AR) "تسجيل الخروج من الحساب" else "Sign out of account"

    val accountSignedInViaGoogle: String
        get() = if (language == AppLanguage.AR) "مربوط بجوجل" else "Linked via Google"

    val accountSignedInViaEmail: String
        get() = if (language == AppLanguage.AR) "مربوط بالبريد" else "Linked via Email"

    val accountEmailAuthTitle: String
        get() = if (language == AppLanguage.AR) "تسجيل الدخول أو إنشاء حساب" else "Sign in or link email"

    val accountPasswordField: String
        get() = if (language == AppLanguage.AR) "كلمة المرور" else "Password"

    val accountAuthSubmit: String
        get() = if (language == AppLanguage.AR) "ربط الحساب" else "Link account"

    val accountSecuritySectionTitle: String
        get() = if (language == AppLanguage.AR) "الأمان وخصوصية الخزنة" else "Security & Vault Lock"

    val accountVaultLockLabel: String
        get() = if (language == AppLanguage.AR) "قفل الخزنة بالبصمة" else "Lock Vault with Biometrics"

    val accountVaultLockDesc: String
        get() = if (language == AppLanguage.AR) {
            "طلب البصمة أو كلمة مرور الجهاز عند فتح خزنة الكبسولات."
        } else {
            "Require fingerprint or device lock when opening your sealed vault."
        }

    val accountVaultUnlockTitle: String
        get() = if (language == AppLanguage.AR) "فتح خزنة FutureMe" else "Unlock FutureMe Vault"

    val accountVaultUnlockSub: String
        get() = if (language == AppLanguage.AR) {
            "تحقق من هويتك للدخول إلى رسائلك المقفولة."
        } else {
            "Verify your identity to open your sealed capsules."
        }

    val accountChangePasswordLabel: String
        get() = if (language == AppLanguage.AR) "تغيير كلمة المرور" else "Change password"

    val accountChangePasswordDesc: String
        get() = if (language == AppLanguage.AR) {
            "تحديث كلمة مرور حسابك المستقبلية."
        } else {
            "Update your FutureMe account password."
        }

    val accountCurrentPassword: String
        get() = if (language == AppLanguage.AR) "كلمة المرور الحالية" else "Current password"

    val accountNewPassword: String
        get() = if (language == AppLanguage.AR) "كلمة المرور الجديدة" else "New password"

    val accountConfirmPassword: String
        get() = if (language == AppLanguage.AR) "تأكيد كلمة المرور الجديدة" else "Confirm new password"

    val accountPasswordUpdated: String
        get() = if (language == AppLanguage.AR) "تم تحديث كلمة المرور" else "Password updated"

    val accountPasswordMismatch: String
        get() = if (language == AppLanguage.AR) "كلمة المرور قصيرة أو غير متطابقة" else "Passwords must match (min 6 chars)"

    val accountDangerSectionTitle: String
        get() = if (language == AppLanguage.AR) "منطقة الخطر" else "Danger Zone"

    val accountDangerDesc: String
        get() = if (language == AppLanguage.AR) {
            "حذف الحساب ومسح كل الكبسولات النصية والصوتية نهائياً من الجهاز."
        } else {
            "Delete your account and permanently erase all sealed text & voice capsules."
        }

    val accountHoldToWipeLabel: String
        get() = if (language == AppLanguage.AR) "اضغط مطوّلاً لحذف الحساب وكل الكبسولات" else "Hold to delete account & capsules"

    val accountWipeAuthTitle: String
        get() = if (language == AppLanguage.AR) "تأكيد حذف الحساب نهائياً" else "Verify to delete account"

    val accountWipeAuthSub: String
        get() = if (language == AppLanguage.AR) {
            "استخدم البصمة أو كلمة مرور الجهاز لمسح حسابك وكل الكبسولات."
        } else {
            "Use fingerprint or device lock to permanently erase your account and capsules."
        }

    val accountWipeUnavailableBody: String
        get() = if (language == AppLanguage.AR) {
            "لا توجد بصمة أو قفل شاشة على هذا الجهاز. أكّد أدناه لحذف الحساب وكل الكبسولات نهائياً."
        } else {
            "No fingerprint or screen lock is configured. Confirm below to permanently wipe your account and capsules."
        }

    val accountWipedFeedback: String
        get() = if (language == AppLanguage.AR) "تم مسح بيانات الحساب والكبسولات" else "Account & capsules erased"

    val accountCredentialsTitle: String
        get() = if (language == AppLanguage.AR) "بيانات الدخول" else "Account Credentials"

    val accountNotSetLabel: String
        get() = if (language == AppLanguage.AR) "غير محدد" else "Not set"

    val accountHoldToDeleteSimple: String
        get() = if (language == AppLanguage.AR) "اضغط مطوّلاً لحذف الحساب" else "Hold to delete account"

    // Connection URL & Password
    val connectionUrlLabel: String
        get() = "URL"

    val connectionUrlHint: String
        get() = "https://api.example.com"

    val connectionPasswordLabel: String
        get() = "Password"

    val connectionInvalidUrl: String
        get() = if (language == AppLanguage.AR) {
            "أدخل رابطاً صحيحاً يبدأ بـ http:// أو https://"
        } else {
            "Enter a valid URL starting with http:// or https://"
        }

    val connectionConfiguredBadge: String
        get() = if (language == AppLanguage.AR) "مُهيّأ" else "Configured"

    val connectionConnectedValue: String
        get() = if (language == AppLanguage.AR) "متصل" else "Connected"

    val connectionCheckingValue: String
        get() = if (language == AppLanguage.AR) "جارٍ الفحص…" else "Checking…"

    val connectionSignedOutValue: String
        get() = if (language == AppLanguage.AR) "غير مسجل الدخول" else "Not signed in"

    val connectionUncheckedValue: String
        get() = if (language == AppLanguage.AR) "غير مفحوص" else "Not checked"

    val telegramSignInFirst: String
        get() = if (language == AppLanguage.AR) "سجّل الدخول الأول، وبعدين اطلب كود الربط" else "Sign in first, then ask for a link code"

    val telegramSessionExpired: String
        get() = if (language == AppLanguage.AR) "انتهت جلستك. سجّل الدخول تاني واطلب كود جديد" else "Your session expired. Sign in again and request a new code"

    val telegramOffline: String
        get() = if (language == AppLanguage.AR) "مفيش اتصال بالسيرفر. جرّب تاني" else "Could not reach the server. Try again"

    val telegramServerRefused: String
        get() = if (language == AppLanguage.AR) "السيرفر رفض الطلب. جرّب بعد لحظة" else "The server refused the request. Try again in a moment"

    val connectionSavedFeedback: String
        get() = if (language == AppLanguage.AR) "تم حفظ إعدادات الاتصال" else "Connection saved"

    // App Updates
    val sectionUpdates: String
        get() = if (language == AppLanguage.AR) "التحديثات" else "Updates"

    val updateCurrentVersionLabel: String
        get() = if (language == AppLanguage.AR) "إصدار التطبيق الحالي" else "Current app version"

    val updateVersionFormat: (String, Int) -> String
        get() = { name, code ->
            if (language == AppLanguage.AR) "الإصدار $name (بناء $code)" else "v$name (Build $code)"
        }

    val updateVersionShort: (String) -> String
        get() = { name -> "v$name" }

    val updateAvailableBadge: String
        get() = if (language == AppLanguage.AR) "يتوفر تحديث" else "Update available"

    val updateAvailableTitle: (String) -> String
        get() = { version ->
            if (language == AppLanguage.AR) "يتوفر إصدار جديد v$version" else "New update v$version available"
        }

    val updateUpToDateLabel: String
        get() = if (language == AppLanguage.AR) "تستخدم أحدث إصدار" else "You're on the latest version"

    val updateCheckingLabel: String
        get() = if (language == AppLanguage.AR) "جارٍ التحقق من التحديثات…" else "Checking for updates…"

    val updateCheckingShort: String
        get() = if (language == AppLanguage.AR) "جارٍ التحقق…" else "Checking…"

    val updateCheckButton: String
        get() = if (language == AppLanguage.AR) "التحقق من التحديثات" else "Check for updates"

    val updateNowButton: String
        get() = if (language == AppLanguage.AR) "تحديث الآن" else "Update now"

    val updateCancelDownloadButton: String
        get() = if (language == AppLanguage.AR) "إلغاء التنزيل" else "Cancel download"

    val updateOpenButton: String
        get() = if (language == AppLanguage.AR) "تثبيت / فتح التحديث" else "Install / Open update"

    val updateDownloadingLabel: String
        get() = if (language == AppLanguage.AR) "جارٍ تنزيل التحديث…" else "Downloading update…"

    val updateReadyTitle: String
        get() = if (language == AppLanguage.AR) "اكتمل تنزيل التحديث" else "Update downloaded"

    val updateReadyBody: String
        get() = if (language == AppLanguage.AR) {
            "التحديث جاهز الآن. اضغط لفتح صفحة التثبيت أو الحزمة."
        } else {
            "The update package is downloaded and ready to open."
        }

    val updateLastCheckedLabel: (String) -> String
        get() = { timeText ->
            if (language == AppLanguage.AR) "آخر فحص: $timeText" else "Last checked: $timeText"
        }

    val updateNotCheckedYet: String
        get() = if (language == AppLanguage.AR) "لم يتم الفحص بعد" else "Not checked yet"

    val updateNotificationsToggleLabel: String
        get() = if (language == AppLanguage.AR) "إشعارات توفر التحديثات" else "Update availability notifications"

    val updateNoServerNotice: String
        get() = if (language == AppLanguage.AR) {
            "أضف رابط الخادم في قسم الاتصال للتحقق من التحديثات وتنزيلها."
        } else {
            "Add your server URL in Connection settings to check and download updates."
        }

    val updateGoToConnectionButton: String
        get() = if (language == AppLanguage.AR) "الانتقال إلى الاتصال" else "Open Connection"

    val updateInvalidUrlError: String
        get() = if (language == AppLanguage.AR) {
            "رابط الخادم غير صالح. تأكد من بدئه بـ https:// أو http://"
        } else {
            "Invalid server URL. Ensure it starts with https:// or http://"
        }

    val updateNetworkError: String
        get() = if (language == AppLanguage.AR) {
            "تعذر الوصول إلى جت هب للتحقق من التحديثات. تحقق من الشبكة."
        } else {
            "Could not reach GitHub to check for updates. Check the network."
        }

    val updateInvalidManifestError: String
        get() = if (language == AppLanguage.AR) {
            "تنسيق بيانات التحديث من الخادم غير مكتمل."
        } else {
            "Invalid update manifest returned by server."
        }

    val updateDownloadFailedError: String
        get() = if (language == AppLanguage.AR) {
            "تعذر إكمال تنزيل التحديث. حاول مرة أخرى."
        } else {
            "Failed to download update package. Please retry."
        }

    val updateChecksumError: String
        get() = if (language == AppLanguage.AR) {
            "فشل التحقق من سلامة حزمة التحديث (SHA-256)."
        } else {
            "Update package verification failed (SHA-256 mismatch)."
        }

    val updateVerifiedBadge: String
        get() = if (language == AppLanguage.AR) "تم التحقق من التوقيع" else "Signature verified"

    val updateSignatureMismatchError: String
        get() = if (language == AppLanguage.AR) {
            "الحزمة التي تم تنزيلها ليست موقّعة بمفتاح التطبيق، فتم حذفها."
        } else {
            "The downloaded package is not signed with this app's key, so it was deleted."
        }

    val updateNotifChannelName: String
        get() = if (language == AppLanguage.AR) "تحديثات التطبيق" else "App Updates"

    val updateNotifChannelDesc: String
        get() = if (language == AppLanguage.AR) {
            "إشعارات توفر تحديثات FutureMe وتقدم التنزيل"
        } else {
            "Notifications when new FutureMe updates are available and download progress"
        }

    val updateNotifAvailableTitle: String
        get() = if (language == AppLanguage.AR) "يتوفر تحديث جديد لـ FutureMe" else "FutureMe update available"

    val updateNotifAvailableBody: (String) -> String
        get() = { version ->
            if (language == AppLanguage.AR) {
                "الإصدار الجديد v$version متاح الآن للتنزيل."
            } else {
                "Version v$version is ready to download."
            }
        }

    val updateNotifDownloadingTitle: (String) -> String
        get() = { version ->
            if (language == AppLanguage.AR) "جارٍ تنزيل FutureMe v$version" else "Downloading FutureMe v$version"
        }

    val updateNotifReadyTitle: String
        get() = if (language == AppLanguage.AR) "اكتمل تنزيل التحديث" else "Update ready"

    val updateNotifReadyBody: (String) -> String
        get() = { version ->
            if (language == AppLanguage.AR) {
                "تم تنزيل الإصدار v$version بنجاح."
            } else {
                "Version v$version finished downloading."
            }
        }

    // Owner Invite Codes Section
    val sectionInvites: String
        get() = if (language == AppLanguage.AR) "كود الدعوة" else "Invite Codes"
    val inviteSectionSummary: String
        get() = if (language == AppLanguage.AR) "إنشاء وإدارة أكواد التسجيل" else "Generate & manage signup codes"
    val inviteOwnerNotice: String
        get() = if (language == AppLanguage.AR) {
            "الكود بيسمح لشخص واحد يعمل حساب. مفيش حد غيرك شايف الشاشة دي."
        } else {
            "A code lets one person create an account. Only you can see this."
        }
    val inviteCreateButton: String
        get() = if (language == AppLanguage.AR) "كود جديد" else "Create code"
    val inviteCreatingLabel: String
        get() = if (language == AppLanguage.AR) "بيتعمل…" else "Creating…"
    val inviteCreatedHint: String
        get() = if (language == AppLanguage.AR) "الكود بيظهر مرة واحدة. انسخه دلوقتي." else "Shown once. Copy it now."
    val inviteCopyButton: String
        get() = if (language == AppLanguage.AR) "نسخ" else "Copy"
    val inviteShareButton: String
        get() = if (language == AppLanguage.AR) "مشاركة" else "Share"
    val inviteShareSubject: String
        get() = if (language == AppLanguage.AR) "دعوة للانضمام إلى Futurity" else "Invitation to join Futurity"
    /** The share action sends the link, not the bare code: the code travels inside it. */
    val inviteShareBody: (String) -> String
        get() = { link ->
            if (language == AppLanguage.AR) {
                "انضم إليّ على Futurity من الرابط ده:\n$link\nالكود جوّه الرابط، مش هتحتاج تكتبه."
            } else {
                "Join me on Futurity:\n$link\nThe code is inside the link, so you will not have to type it."
            }
        }
    val inviteShareLinkLabel: String
        get() = if (language == AppLanguage.AR) "الرابط اللي هيتبعت" else "The link that gets sent"
    /** Shown on the sign-in screen when the app was opened from an invite link. */
    val inviteLinkAppliedTitle: String
        get() = if (language == AppLanguage.AR) "الدعوة جاهزة" else "Invite applied"
    val inviteLinkAppliedBody: String
        get() = if (language == AppLanguage.AR) {
            "الرابط جاب الكود معاه، فهيتحط لوحده في صفحة التسجيل. كمّل من هناك عشان تعمل حسابك."
        } else {
            "The link brought the code with it, so the sign-up page fills it in for you. Continue there to create your account."
        }
    val inviteLinkContinue: String
        get() = if (language == AppLanguage.AR) "كمّل التسجيل" else "Continue sign-up"
    val inviteListTitle: String
        get() = if (language == AppLanguage.AR) "الأكواد" else "Codes"
    val inviteNoCodesYet: String
        get() = if (language == AppLanguage.AR) "مفيش أكواد لسه." else "No codes yet."
    val inviteExpiresInDaysLabel: String
        get() = if (language == AppLanguage.AR) "الكود الجديد صالح ٣٠ يوم" else "New codes last 30 days"
    val inviteRefreshTooltip: String
        get() = if (language == AppLanguage.AR) "تحديث" else "Refresh"
    val inviteStatusAvailable: String
        get() = if (language == AppLanguage.AR) "متاح" else "Available"
    val inviteStatusUsed: String
        get() = if (language == AppLanguage.AR) "مستخدم" else "Used"
    val inviteStatusRevoked: String
        get() = if (language == AppLanguage.AR) "ملغي" else "Revoked"
    val inviteStatusExpired: String
        get() = if (language == AppLanguage.AR) "منتهي" else "Expired"
    val inviteRevokeAction: String
        get() = if (language == AppLanguage.AR) "إلغاء" else "Revoke"
    val inviteRevokeConfirmTitle: String
        get() = if (language == AppLanguage.AR) "تلغي الكود ده؟" else "Revoke this code?"
    val inviteRevokeConfirmBody: (String) -> String
        get() = { code ->
            if (language == AppLanguage.AR) "الكود $code مش هينفع يتسجل بيه بعد كده."
            else "$code can no longer be used to sign up."
        }
    val inviteRetry: String
        get() = if (language == AppLanguage.AR) "حاول تاني" else "Retry"
    val inviteErrorNotOwner: String
        get() = if (language == AppLanguage.AR) "الحساب ده مش حساب المالك." else "This account is not the owner."
    val inviteErrorTooMany: String
        get() = if (language == AppLanguage.AR) "محاولات كتير في وقت قصير. جرّب بعد شوية." else "Too many attempts. Try again later."
    val inviteErrorNotFound: String
        get() = if (language == AppLanguage.AR) "الكود ده مش موجود على السيرفر." else "That code is not on the server."
    val inviteErrorOffline: String
        get() = if (language == AppLanguage.AR) "مش قادر أوصل للسيرفر." else "Could not reach the server."
    val inviteErrorServer: (String) -> String
        get() = { code ->
            if (language == AppLanguage.AR) "السيرفر رفض الطلب ($code)." else "The server refused the request ($code)."
        }

    // Appearance Font Toggle
    val useSystemFontLabel: String
        get() = if (language == AppLanguage.AR) "الخط الافتراضي للجهاز" else "Device default font"

    val appFontOptionLabel: String
        get() = if (language == AppLanguage.AR) "خط التطبيق" else "App font"

    val systemFontOptionLabel: String
        get() = if (language == AppLanguage.AR) "خط الجهاز" else "Device font"
}

val EnglishStrings = AppStrings(
    language = AppLanguage.EN,
    appName = "FutureMe",
    tagline = "Write something today. Let your future self discover it another day.",
    localDemoBadge = "PRIVATE VAULT",
    navHome = "Home",
    navMessages = "Messages",
    navTimeline = "Timeline",
    navStats = "Statistics",
    navSettings = "Settings",
    next = "Next",
    previous = "Previous",
    skip = "Skip",
    getStarted = "Begin",
    back = "Back",
    cancel = "Cancel",
    save = "Save",
    confirm = "Confirm",
    delete = "Delete",
    edit = "Edit",
    preview = "Preview",
    close = "Close",
    clear = "Clear",
    done = "Done",
    viewAll = "View all",
    discard = "Discard",
    keepEditing = "Keep editing",
    saveAsDraft = "Save draft",
    retry = "Retry",
    simulatedNotice = "Stored safely on this device.",
    onboard1Title = "Write it. Feel it.\nLet it go.",
    onboard1Body = "A quiet private sanctuary to preserve the thoughts, gratitude, and quiet truths of today.",
    onboard2Title = "Your future\nis waiting.",
    onboard2Body = "Seal written letters or voice capsules to unlock on a meaningful date months or years ahead.",
    onboard3Title = "Your memories\nstay yours.",
    onboard3Body = "Private spaces designed to feel timeless, calm, and deeply personal.",
    loginWelcome = "Welcome back",
    loginSubtitle = "Enter your personal vault to continue your story.",
    usernameLabel = "Username",
    usernamePlaceholder = "e.g. abdullah",
    passwordLabel = "Password",
    passwordPlaceholder = "Enter your password",
    showPassword = "Show password",
    hidePassword = "Hide password",
    loginButton = "Enter FutureMe",
    loginErrorEmpty = "Please enter both your username and password.",
    loginErrorInvalid = "Invalid username or password.",
    loginDemoAccountsTitle = "Saved accounts",
    loginDemoHint = "",
    loginSimulationNote = "Sign in to access your private vault.",
    greetingMorning = "Good morning",
    greetingAfternoon = "Good afternoon",
    greetingEvening = "Good evening",
    homeHeroPromptLead = "A word for",
    homeHeroPromptHighlight = "To the Future",
    homeHeroPromptSub = "Sealed now. Opened in time.",
    featuredLabel = "FEATURED CAPSULE",
    newMessage = "Write to your future",
    recordVoice = "Record voice",
    upcomingTitle = "Upcoming capsules",
    homeEmptyTitle = "A quiet beginning",
    homeEmptyBody = "Preserve your first thought or voice note for a day that hasn't arrived yet.",
    homeEmptyAction = "Write your first message",
    sealedUntil = { "Sealed until $it" },
    deliveredOn = { "Delivered $it" },
    draftLabel = "Draft",
    daysRemaining = { days ->
        when {
            days <= 0 -> "Due today"
            days == 1L -> "1 day left"
            else -> "$days days left"
        }
    },
    today = "Today",
    personalNote = "For my future self",
    toRecipient = { "To $it" },
    composerNewTitle = "New capsule",
    composerEditTitle = "Edit draft",
    messageTitleLabel = "Title (optional)",
    messageTitlePlaceholder = "Give this moment a name",
    messageContentLabel = "Your letter",
    messageContentPlaceholder = "Write honestly to the person you are becoming…",
    recipientLabel = "Recipient",
    recipientSelf = "Myself (Personal)",
    deliveryDateLabel = "Delivery date",
    deliveryTimeLabel = "Delivery time",
    scheduleButton = "Seal & schedule",
    saveDraftButton = "Save draft",
    composerErrorContent = "Write a few words before sealing this capsule.",
    composerErrorDate = "Please choose a delivery date in the future.",
    unsavedTitle = "Unsaved letter",
    unsavedBody = "Would you like to preserve this message as a draft or discard it?",
    savedSuccessTitle = "Sealed for the future",
    savedSuccessBody = { "Your letter is safely preserved locally and scheduled to open on $it." },
    draftSavedToast = "Draft saved locally.",
    returnHome = "Return home",
    charCount = { "$it characters" },
    voiceTitle = "Voice capsule",
    voiceIdleStatus = "Ready to record",
    voiceRecordingStatus = "Recording in progress",
    voicePausedStatus = "Recording paused",
    voicePreviewStatus = "Preview your recording",
    voiceSavedStatus = "Voice capsule sealed",
    voiceStart = "Start",
    voicePause = "Pause",
    voiceResume = "Resume",
    voiceStop = "Stop",
    voicePlay = "Play",
    voiceSave = "Seal voice note",
    voiceDeleteConfirmTitle = "Discard recording?",
    voiceDeleteConfirmBody = "This recorded voice draft will be permanently removed.",
    voiceSimulatedBanner = "Microphone permission is required for voice recording.",
    voiceRealBanner = "Voice recording is active and stored securely on this device.",
    voicePermissionDenied = "Microphone permission is required for live recording.",
    voiceUseSimulated = "Continue",
    voiceGrantPermission = "Allow microphone",
    voiceTitlePlaceholder = "Name this voice memory",
    voiceSlideToCancel = "Slide to cancel",
    voiceLockedLabel = "Lock",
    voicePermissionShort = "Allow microphone access to record voice notes",
    voiceMicUnavailable = "Microphone is unavailable on this device",
    libraryTitle = "Message library",
    searchPlaceholder = "Search titles or words…",
    tabAll = "All",
    tabUpcoming = "Upcoming",
    tabDelivered = "Delivered",
    tabDrafts = "Drafts",
    filterAllTypes = "All types",
    filterText = "Letters",
    filterVoice = "Voice",
    sortSoonest = "Soonest first",
    sortLatest = "Latest first",
    emptyUpcomingTitle = "No scheduled capsules",
    emptyUpcomingBody = "Seal a letter or voice note to meet your future self.",
    emptyDeliveredTitle = "Nothing delivered yet",
    emptyDeliveredBody = "Opened capsules and past reflections will rest here.",
    emptyDraftsTitle = "No drafts waiting",
    emptyDraftsBody = "Unfinished letters you save will appear here safely.",
    emptySearchTitle = "No matching capsules",
    emptySearchBody = "Try a different phrase or clear your active filters.",
    deleteMessageTitle = "Delete capsule?",
    deleteMessageBody = "This action permanently removes the message from your vault.",
    deletedToast = "Capsule deleted.",
    typeText = "Letter",
    typeVoice = "Voice",
    statusUpcoming = "Upcoming",
    statusDelivered = "Delivered",
    statusDraft = "Draft",
    detailsTitle = "Capsule",
    lockedTitle = "Sealed for another day",
    lockedBody = { "This message remains closed until $it. Let time do its quiet work." },
    writtenOn = { "Written $it" },
    audioPlaybackTitle = "Audio capsule",
    simulatedPlaybackNote = "Audio playback unavailable.",
    recipientPrefix = "Recipient",
    voiceDuration = { "Duration $it" },
    timelineTitle = "Timeline",
    timelineSubtitle = "Past reflections, present thoughts, and sealed futures.",
    sectionPast = "Past",
    sectionPresent = "Present",
    sectionFuture = "Future",
    timelineEmptyTitle = "Your timeline is quiet",
    timelineEmptyBody = "Write your first letter to begin mapping moments across time.",
    statsTitle = "Statistics",
    statsSubtitle = "Derived from your active account's local archive.",
    statTotalMessages = "Total messages",
    statVoiceRecordings = "Voice capsules",
    statMemories = "Memories",
    statUpcoming = "Upcoming",
    statDelivered = "Delivered",
    statDrafts = "Drafts",
    rangeAllTime = "All time",
    rangeYear = "12 months",
    rangeQuarter = "90 days",
    statsBreakdownTitle = "Archive composition",
    statsCadenceTitle = "Monthly activity",
    statsLocalNote = "Figures reflect your active archive.",
    familyTitle = "Family",
    familySubtitle = "Private spaces for each member.",
    activeMemberBadge = "Active",
    inactiveMemberBadge = "Inactive",
    addMember = "Add member",
    editMember = "Edit member",
    switchAccount = "Switch account",
    deactivateMember = "Deactivate",
    reactivateMember = "Reactivate",
    memberDisplayName = "Display name",
    memberUsername = "Username",
    memberPassword = "Password",
    memberRelation = "Role / Relation",
    deactivateTitle = { "Deactivate $it?" },
    deactivateBody = "This account will be marked inactive.",
    switchedToast = { "Switched to $it" },
    memberCreatedToast = "Family member added locally.",
    memberUpdatedToast = "Member details updated.",
    memberErrorFields = "Please fill in display name and username.",
    memberErrorDuplicate = "That username is already used.",
    familyPrivacyNote = "Frontend account separation only. Real authorization is handled by the backend.",
    settingsTitle = "Settings",
    sectionAccount = "Account",
    sectionAppearance = "Appearance",
    sectionAnimation = "Golden Rain & Motion",
    sectionLanguage = "Language",
    sectionNotifications = "Notifications",
    sectionConnection = "Connection",
    darkAppearanceLabel = "Matte Black theme",
    darkAppearanceDesc = "Pure matte black (#000000) canvas",
    goldAccentLabel = "Gold signature",
    goldAccentDesc = "Restrained antique gold (#D6AF62)",
    themeBlackGold = "Black & Gold",
    themeBlackGoldDesc = "Matte obsidian with antique gold",
    themeWhiteGold = "White & Gold",
    themeWhiteGoldDesc = "Warm ivory silk with burnished gold",
    themeSilverBlack = "Silver & Black",
    themeSilverBlackDesc = "Matte black night with liquid silver",
    themeWhiteSilver = "White & Silver",
    themeWhiteSilverDesc = "Crisp pearl white with brushed silver",
    goldenRainLabel = "Golden Rain",
    goldenRainDesc = "Localized gold dust on save, record & reveal",
    animationIntensityLabel = "Particle intensity",
    intensitySubtle = "Subtle",
    intensityBalanced = "Balanced",
    intensityExpressive = "Expressive",
    reducedMotionLabel = "Reduced motion",
    reducedMotionDesc = "Minimize transitions and pause ambient drift",
    notificationsLabel = "Notifications",
    notificationsDesc = "Manage delivery notifications",
    upcomingAlertsLabel = "Upcoming reminders",
    upcomingAlertsDesc = "Notify when a scheduled capsule opens",
    connectionLabel = "Service connection",
    connectionOfflineValue = "Not connected",
    syncStatusLabel = "Synchronization",
    syncPendingValue = "Not connected",
    manageFamily = "Family members",
    signOut = "Sign out",
    signOutTitle = "Sign out?",
    signOutBody = "Your current session will close.",
    vaultTitle = "The Vault",
    vaultSubtitleCount = { sealed, ready ->
        when {
            sealed == 0 && ready == 0 -> "No sealed capsules yet"
            sealed == 0 && ready == 1 -> "1 capsule ready to open"
            sealed == 0 -> "$ready capsules ready to open"
            ready == 0 && sealed == 1 -> "1 capsule awaiting its moment"
            ready == 0 -> "$sealed capsules awaiting their moment"
            else -> "$ready ready · $sealed sealed"
        }
    },
    vaultEmptyTitle = "Your vault is quiet",
    vaultEmptyBody = "Write a thought or record your voice from the home screen to seal it with a countdown.",
    vaultSealedNoteLabel = "Sealed letter",
    vaultSealedVoiceLabel = "Sealed voice note",
    vaultSentOnLabel = { "Sent $it" },
    vaultOpensOnLabel = { "Opens $it" },
    vaultReadyToOpen = "Time has come — tap to open",
    vaultTapToHide = "Tap to fold back",
    vaultDeleteTitle = "Delete sealed capsule?",
    vaultDeleteBody = "This message will be permanently removed from your vault.",
    vaultVoicePlayError = "Audio file is unavailable on this device.",
    vaultVoiceStillSending = "The recording is still being saved. Give it a moment, then tap play again.",
    vaultVoiceUnavailable = "The server does not have this recording yet. It will appear once the capsule finishes sending.",
    vaultSealedToast = "Sealed inside your vault",
    months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    ),
    weekdaysShort = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
)

val ArabicStrings = AppStrings(
    language = AppLanguage.AR,
    appName = "FutureMe",
    tagline = "اكتب شيئاً اليوم. ودع نفسك في المستقبل تكتشفه يوماً ما.",
    localDemoBadge = "خزنة خاصة",
    navHome = "الرئيسية",
    navMessages = "الرسائل",
    navTimeline = "الخط الزمني",
    navStats = "الإحصاءات",
    navSettings = "الإعدادات",
    next = "التالي",
    previous = "السابق",
    skip = "تخطي",
    getStarted = "ابدأ",
    back = "رجوع",
    cancel = "إلغاء",
    save = "حفظ",
    confirm = "تأكيد",
    delete = "حذف",
    edit = "تعديل",
    preview = "معاينة",
    close = "إغلاق",
    clear = "مسح",
    done = "تم",
    viewAll = "عرض الكل",
    discard = "تجاهل",
    keepEditing = "متابعة الكتابة",
    saveAsDraft = "حفظ كمسودة",
    retry = "إعادة المحاولة",
    simulatedNotice = "محفوظة بأمان على جهازك.",
    onboard1Title = "اكتبها. اشعر بها.\nواتركها للزمن.",
    onboard1Body = "مساحة هادئة وخاصة لحفظ أفكارك وامتنانك وتفاصيلك الصادقة اليوم.",
    onboard2Title = "مستقبلك\nبانتظارك.",
    onboard2Body = "اختم رسائلك المكتوبة أو تسجيلاتك الصوتية لتُفتح في تاريخ تختاره بعد أشهر أو سنوات.",
    onboard3Title = "ذكرياتك\nتبقى لك.",
    onboard3Body = "تجربة شخصية هادئة تحفظ رسائلك بخصوصية تامة.",
    loginWelcome = "أهلاً بعودتك",
    loginSubtitle = "ادخل إلى خزنتك الخاصة لمواصلة رحلتك.",
    usernameLabel = "اسم المستخدم",
    usernamePlaceholder = "مثال: abdullah",
    passwordLabel = "كلمة المرور",
    passwordPlaceholder = "أدخل كلمة المرور",
    showPassword = "إظهار كلمة المرور",
    hidePassword = "إخفاء كلمة المرور",
    loginButton = "الدخول إلى FutureMe",
    loginErrorEmpty = "يرجى إدخال اسم المستخدم وكلمة المرور.",
    loginErrorInvalid = "اسم المستخدم أو كلمة المرور غير صحيحة.",
    loginDemoAccountsTitle = "الحسابات المحفوظة",
    loginDemoHint = "",
    loginSimulationNote = "سجّل الدخول للوصول إلى خزنتك الخاصة.",
    greetingMorning = "صباح الخير",
    greetingAfternoon = "مساء النور",
    greetingEvening = "مساء الخير",
    homeHeroPromptLead = "اترك كلمةً اليوم",
    homeHeroPromptHighlight = "إلى المستقبل",
    homeHeroPromptSub = "تُحفظ الآن، وتُفتح في أوانها.",
    featuredLabel = "الكبسولة المميزة",
    newMessage = "اكتب إلى مستقبلك",
    recordVoice = "تسجيل صوتي",
    upcomingTitle = "الرسائل القادمة",
    homeEmptyTitle = "بداية هادئة",
    homeEmptyBody = "احفظ أول فكرة أو رسالة صوتية ليوم لم يأتِ بعد.",
    homeEmptyAction = "اكتب أول رسالة",
    sealedUntil = { "مغلقة حتى $it" },
    deliveredOn = { "وصلت في $it" },
    draftLabel = "مسودة",
    daysRemaining = { days ->
        when {
            days <= 0 -> "موعدها اليوم"
            days == 1L -> "يتبقى يوم واحد"
            days == 2L -> "يتبقى يومان"
            days in 3..10 -> "يتبقى $days أيام"
            else -> "يتبقى $days يوماً"
        }
    },
    today = "اليوم",
    personalNote = "إلى نفسي في المستقبل",
    toRecipient = { "إلى $it" },
    composerNewTitle = "كبسولة جديدة",
    composerEditTitle = "تعديل المسودة",
    messageTitleLabel = "العنوان (اختياري)",
    messageTitlePlaceholder = "أعطِ هذه اللحظة اسماً",
    messageContentLabel = "رسالتك",
    messageContentPlaceholder = "اكتب بصدق إلى الشخص الذي ستصبحه…",
    recipientLabel = "المستلم",
    recipientSelf = "نفسي (شخصي)",
    deliveryDateLabel = "تاريخ التسليم",
    deliveryTimeLabel = "وقت التسليم",
    scheduleButton = "ختم وجدولة",
    saveDraftButton = "حفظ كمسودة",
    composerErrorContent = "اكتب بعض الكلمات قبل ختم هذه الرسالة.",
    composerErrorDate = "يرجى اختيار تاريخ تسليم في المستقبل.",
    unsavedTitle = "رسالة غير محفوظة",
    unsavedBody = "هل تود حفظ هذه الرسالة كمسودة أم تجاهلها؟",
    savedSuccessTitle = "خُتمت للمستقبل",
    savedSuccessBody = { "حُفظت رسالتك محلياً وجُدولت لتُفتح في $it." },
    draftSavedToast = "حُفظت المسودة محلياً.",
    returnHome = "العودة للرئيسية",
    charCount = { "$it حرفاً" },
    voiceTitle = "رسالة صوتية",
    voiceIdleStatus = "جاهز للتسجيل",
    voiceRecordingStatus = "جارٍ التسجيل",
    voicePausedStatus = "تم إيقاف التسجيل مؤقتاً",
    voicePreviewStatus = "معاينة التسجيل",
    voiceSavedStatus = "تم حفظ الرسالة الصوتية",
    voiceStart = "ابدأ",
    voicePause = "إيقاف مؤقت",
    voiceResume = "استئناف",
    voiceStop = "إنهاء",
    voicePlay = "تشغيل",
    voiceSave = "ختم التسجيل",
    voiceDeleteConfirmTitle = "تجاهل التسجيل؟",
    voiceDeleteConfirmBody = "سيُحذف هذا التسجيل الصوتي المؤقت نهائياً.",
    voiceSimulatedBanner = "يلزم إذن الميكروفون لتسجيل الرسائل الصوتية.",
    voiceRealBanner = "التسجيل الحي عبر الميكروفون مفعّل ويُحفظ بأمان على الجهاز.",
    voicePermissionDenied = "يلزم إذن الميكروفون للتسجيل الفعلي.",
    voiceUseSimulated = "متابعة",
    voiceGrantPermission = "السماح بالميكروفون",
    voiceTitlePlaceholder = "سمِّ هذه الذكرى الصوتية",
    voiceSlideToCancel = "اسحب للإلغاء",
    voiceLockedLabel = "قفل",
    voicePermissionShort = "اسمح بصلاحية الميكروفون لتسجيل الرسائل الصوتية",
    voiceMicUnavailable = "الميكروفون غير متاح حالياً على هذا الجهاز",
    libraryTitle = "مكتبة الرسائل",
    searchPlaceholder = "ابحث في العناوين أو المحتوى…",
    tabAll = "الكل",
    tabUpcoming = "القادمة",
    tabDelivered = "المستلمة",
    tabDrafts = "المسودات",
    filterAllTypes = "الكل",
    filterText = "مكتوبة",
    filterVoice = "صوتية",
    sortSoonest = "الأقرب أولاً",
    sortLatest = "الأبعد أولاً",
    emptyUpcomingTitle = "لا توجد رسائل مجدولة",
    emptyUpcomingBody = "اكتب رسالة أو سجّل صوتك للقاء نفسك في المستقبل.",
    emptyDeliveredTitle = "لا توجد رسائل مستلمة بعد",
    emptyDeliveredBody = "ستظهر هنا الكبسولات المفتوحة وذكرياتك السابقة.",
    emptyDraftsTitle = "لا توجد مسودات",
    emptyDraftsBody = "ستُحفظ رسائلك غير المكتملة هنا بأمان.",
    emptySearchTitle = "لا توجد نتائج مطابقة",
    emptySearchBody = "جرّب عبارة أخرى أو امسح عوامل التصفية.",
    deleteMessageTitle = "حذف الكبسولة؟",
    deleteMessageBody = "سيؤدي هذا إلى إزالة الرسالة نهائياً من خزنتك.",
    deletedToast = "تم حذف الكبسولة.",
    typeText = "مكتوبة",
    typeVoice = "صوتية",
    statusUpcoming = "قادمة",
    statusDelivered = "مستلمة",
    statusDraft = "مسودة",
    detailsTitle = "الكبسولة",
    lockedTitle = "مغلقة ليوم آخر",
    lockedBody = { "تبقى هذه الرسالة مغلقة حتى $it. دع الزمن يؤدي عمله بهدوء." },
    writtenOn = { "كُتبت في $it" },
    audioPlaybackTitle = "تشغيل صوتي",
    simulatedPlaybackNote = "تعذّر تشغيل الصوت.",
    recipientPrefix = "المستلم",
    voiceDuration = { "المدة $it" },
    timelineTitle = "الخط الزمني",
    timelineSubtitle = "ذكريات الماضي، لحظات الحاضر، ورسائل المستقبل.",
    sectionPast = "الماضي",
    sectionPresent = "الحاضر",
    sectionFuture = "المستقبل",
    timelineEmptyTitle = "الخط الزمني هادئ",
    timelineEmptyBody = "اكتب أول رسالة لتبدأ رسم لحظاتك عبر الزمن.",
    statsTitle = "الإحصاءات",
    statsSubtitle = "مستخلصة من أرشيف الحساب النشط محلياً.",
    statTotalMessages = "إجمالي الرسائل",
    statVoiceRecordings = "التسجيلات الصوتية",
    statMemories = "الذكريات",
    statUpcoming = "القادمة",
    statDelivered = "المستلمة",
    statDrafts = "المسودات",
    rangeAllTime = "كل الوقت",
    rangeYear = "12 شهراً",
    rangeQuarter = "90 يوماً",
    statsBreakdownTitle = "تكوين الأرشيف",
    statsCadenceTitle = "النشاط الشهري",
    statsLocalNote = "تعكس الأرقام أرشيف حسابك النشط.",
    familyTitle = "العائلة",
    familySubtitle = "مساحات خاصة لكل فرد.",
    activeMemberBadge = "نشط",
    inactiveMemberBadge = "غير نشط",
    addMember = "إضافة فرد",
    editMember = "تعديل الفرد",
    switchAccount = "تبديل الحساب",
    deactivateMember = "تعطيل",
    reactivateMember = "إعادة تفعيل",
    memberDisplayName = "الاسم المعروض",
    memberUsername = "اسم المستخدم",
    memberPassword = "كلمة المرور",
    memberRelation = "الصفة / القرابة",
    deactivateTitle = { "تعطيل حساب $it؟" },
    deactivateBody = "سيتم تحديد هذا الحساب كغير نشط.",
    switchedToast = { "تم التبديل إلى $it" },
    memberCreatedToast = "تمت إضافة فرد العائلة محلياً.",
    memberUpdatedToast = "تم تحديث بيانات الفرد.",
    memberErrorFields = "يرجى إدخال الاسم واسم المستخدم.",
    memberErrorDuplicate = "اسم المستخدم مستخدم بالفعل.",
    familyPrivacyNote = "فصل الحسابات يتم على الواجهة فقط. الصلاحيات الفعلية مسؤولية الخادم.",
    settingsTitle = "الإعدادات",
    sectionAccount = "الحساب",
    sectionAppearance = "المظهر",
    sectionAnimation = "المطر الذهبي والحركة",
    sectionLanguage = "اللغة",
    sectionNotifications = "الإشعارات",
    sectionConnection = "الاتصال",
    darkAppearanceLabel = "الأسود المطفي",
    darkAppearanceDesc = "خلفية سوداء مطفية نقية (#000000)",
    goldAccentLabel = "اللمسة الذهبية",
    goldAccentDesc = "ذهب عتيق هادئ (#D6AF62)",
    themeBlackGold = "أسود وذهبي",
    themeBlackGoldDesc = "أسود مطفي مع ذهب عتيق",
    themeWhiteGold = "أبيض وذهبي",
    themeWhiteGoldDesc = "أبيض عاجي دافئ مع ذهب مصقول",
    themeSilverBlack = "فضي وأسود",
    themeSilverBlackDesc = "أسود ليلي مع فضي لامع",
    themeWhiteSilver = "أبيض وفضي",
    themeWhiteSilverDesc = "أبيض نقي مع فضي هادئ",
    goldenRainLabel = "المطر الذهبي",
    goldenRainDesc = "جزيئات موضعية عند الحفظ والتسجيل والفتح",
    animationIntensityLabel = "كثافة الجزيئات",
    intensitySubtle = "هادئ",
    intensityBalanced = "متوازن",
    intensityExpressive = "غني",
    reducedMotionLabel = "تقليل الحركة",
    reducedMotionDesc = "تقليل الانتقالات وإيقاف الحركة المحيطية",
    notificationsLabel = "الإشعارات",
    notificationsDesc = "إدارة تنبيهات التسليم",
    upcomingAlertsLabel = "تذكير بالرسائل القادمة",
    upcomingAlertsDesc = "التنبيه عند فتح رسالة مجدولة",
    connectionLabel = "حالة الاتصال",
    connectionOfflineValue = "غير متصل",
    syncStatusLabel = "المزامنة",
    syncPendingValue = "غير متصل",
    manageFamily = "أفراد العائلة",
    signOut = "تسجيل الخروج",
    signOutTitle = "تسجيل الخروج؟",
    signOutBody = "ستُغلق جلستك الحالية.",
    vaultTitle = "الخزنة",
    vaultSubtitleCount = { sealed, ready ->
        when {
            sealed == 0 && ready == 0 -> "لا توجد رسائل مختومة بعد"
            sealed == 0 && ready == 1 -> "رسالة واحدة جاهزة للفتح"
            sealed == 0 && ready == 2 -> "رسالتان جاهزتان للفتح"
            sealed == 0 && ready in 3..10 -> "$ready رسائل جاهزة للفتح"
            sealed == 0 -> "$ready رسالة جاهزة للفتح"
            sealed == 1 -> "رسالة واحدة بانتظار موعدها"
            sealed == 2 -> "رسالتان بانتظار موعدهما"
            sealed in 3..10 && ready == 0 -> "$sealed رسائل بانتظار موعدها"
            ready == 0 -> "$sealed رسالة بانتظار موعدها"
            else -> "$ready جاهزة · $sealed مختومة"
        }
    },
    vaultEmptyTitle = "خزنتك هادئة الآن",
    vaultEmptyBody = "اكتب رسالة أو سجّل صوتك من الشاشة الرئيسية، وستُحفظ هنا مخفية مع عداد زمني حتى موعدها.",
    vaultSealedNoteLabel = "رسالة نصية مختومة",
    vaultSealedVoiceLabel = "تسجيل صوتي مختوم",
    vaultSentOnLabel = { "أُرسلت في $it" },
    vaultOpensOnLabel = { "تُفتح في $it" },
    vaultReadyToOpen = "حان موعدها — اضغط للفتح",
    vaultTapToHide = "اضغط للإخفاء",
    vaultDeleteTitle = "حذف الرسالة المختومة؟",
    vaultDeleteBody = "سيتم حذف هذه الرسالة نهائياً ولن تتمكن من استعادتها.",
    vaultVoicePlayError = "ملف التسجيل الصوتي غير متاح.",
    vaultVoiceStillSending = "التسجيل لسه بيتحفظ. استنى لحظة وجرب تشغيله تاني.",
    vaultVoiceUnavailable = "التسجيل لسه موصلش للسيرفر. هيبقى متاح أول ما الكبسولة تخلص إرسال.",
    vaultSealedToast = "خُتمت رسالتك داخل الخزنة",
    months = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    ),
    weekdaysShort = listOf("أحد", "إثن", "ثلا", "أرب", "خمي", "جمع", "سبت")
)

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.AR) ArabicStrings else EnglishStrings

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
val LocalReducedMotion = staticCompositionLocalOf { false }

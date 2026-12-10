package com.example.i18n

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

data class WorldLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val isRtl: Boolean = false
)

data class AppStrings(
    val navHome: String = "Home",
    val navShots: String = "Shots",
    val navFriends: String = "Friends",
    val navChat: String = "Chat",
    val navTrueAi: String = "True AI",
    val navProfile: String = "Profile",
    val navSettings: String = "Settings",
    val searchPlaceholder: String = "Search posts, people, stories, shots…",
    val storiesTitle: String = "Stories",
    val storiesAdd: String = "Your Story",
    val createPostPlaceholder: String = "Share a real moment with TrueBond…",
    val actionPost: String = "Post",
    val actionLike: String = "Like",
    val actionLiked: String = "Liked",
    val actionComment: String = "Comment",
    val actionShare: String = "Share",
    val actionTranslate: String = "Translate",
    val actionOriginal: String = "Original",
    val audiencePublic: String = "Public",
    val audienceFriends: String = "Friends",
    val audienceFriendsOfFriends: String = "Friends of Friends",
    val checkingSafety: String = "Checking safety…",
    val settingsTitle: String = "Settings",
    val offlineTitle: String = "Internet Connection Required",
    val offlineMessage: String = "TrueBond only works with Mobile Data or Wi-Fi turned on so your community stays live, synced, and protected.",
    val chatNewGroup: String = "New Group",
    val chatVoiceMessage: String = "Voice Message",
    val callVoice: String = "Voice Call",
    val callVideo: String = "Video Call",
    val trueAiModeAsk: String = "Ask AI",
    val trueAiModeGenerate: String = "Create Image",
    val trueAiModeEdit: String = "Edit Image"
) {
    fun toTranslatableMap(): Map<String, String> = mapOf(
        "navHome" to navHome,
        "navShots" to navShots,
        "navFriends" to navFriends,
        "navChat" to navChat,
        "navTrueAi" to navTrueAi,
        "navProfile" to navProfile,
        "navSettings" to navSettings,
        "searchPlaceholder" to searchPlaceholder,
        "storiesTitle" to storiesTitle,
        "storiesAdd" to storiesAdd,
        "createPostPlaceholder" to createPostPlaceholder,
        "actionPost" to actionPost,
        "actionLike" to actionLike,
        "actionLiked" to actionLiked,
        "actionComment" to actionComment,
        "actionShare" to actionShare,
        "actionTranslate" to actionTranslate,
        "actionOriginal" to actionOriginal,
        "audiencePublic" to audiencePublic,
        "audienceFriends" to audienceFriends,
        "audienceFriendsOfFriends" to audienceFriendsOfFriends,
        "checkingSafety" to checkingSafety,
        "settingsTitle" to settingsTitle,
        "offlineTitle" to offlineTitle,
        "offlineMessage" to offlineMessage,
        "chatNewGroup" to chatNewGroup,
        "chatVoiceMessage" to chatVoiceMessage,
        "callVoice" to callVoice,
        "callVideo" to callVideo,
        "trueAiModeAsk" to trueAiModeAsk,
        "trueAiModeGenerate" to trueAiModeGenerate,
        "trueAiModeEdit" to trueAiModeEdit
    )

    companion object {
        fun fromTranslatedMap(map: Map<String, String>): AppStrings {
            val base = AppStrings()
            return AppStrings(
                navHome = map["navHome"] ?: base.navHome,
                navShots = map["navShots"] ?: base.navShots,
                navFriends = map["navFriends"] ?: base.navFriends,
                navChat = map["navChat"] ?: base.navChat,
                navTrueAi = map["navTrueAi"] ?: base.navTrueAi,
                navProfile = map["navProfile"] ?: base.navProfile,
                navSettings = map["navSettings"] ?: base.navSettings,
                searchPlaceholder = map["searchPlaceholder"] ?: base.searchPlaceholder,
                storiesTitle = map["storiesTitle"] ?: base.storiesTitle,
                storiesAdd = map["storiesAdd"] ?: base.storiesAdd,
                createPostPlaceholder = map["createPostPlaceholder"] ?: base.createPostPlaceholder,
                actionPost = map["actionPost"] ?: base.actionPost,
                actionLike = map["actionLike"] ?: base.actionLike,
                actionLiked = map["actionLiked"] ?: base.actionLiked,
                actionComment = map["actionComment"] ?: base.actionComment,
                actionShare = map["actionShare"] ?: base.actionShare,
                actionTranslate = map["actionTranslate"] ?: base.actionTranslate,
                actionOriginal = map["actionOriginal"] ?: base.actionOriginal,
                audiencePublic = map["audiencePublic"] ?: base.audiencePublic,
                audienceFriends = map["audienceFriends"] ?: base.audienceFriends,
                audienceFriendsOfFriends = map["audienceFriendsOfFriends"] ?: base.audienceFriendsOfFriends,
                checkingSafety = map["checkingSafety"] ?: base.checkingSafety,
                settingsTitle = map["settingsTitle"] ?: base.settingsTitle,
                offlineTitle = map["offlineTitle"] ?: base.offlineTitle,
                offlineMessage = map["offlineMessage"] ?: base.offlineMessage,
                chatNewGroup = map["chatNewGroup"] ?: base.chatNewGroup,
                chatVoiceMessage = map["chatVoiceMessage"] ?: base.chatVoiceMessage,
                callVoice = map["callVoice"] ?: base.callVoice,
                callVideo = map["callVideo"] ?: base.callVideo,
                trueAiModeAsk = map["trueAiModeAsk"] ?: base.trueAiModeAsk,
                trueAiModeGenerate = map["trueAiModeGenerate"] ?: base.trueAiModeGenerate,
                trueAiModeEdit = map["trueAiModeEdit"] ?: base.trueAiModeEdit
            )
        }
    }
}

val LocalAppStrings = compositionLocalOf { AppStrings() }

object WorldLanguageManager {
    private val RTL_CODES = setOf("ar", "ur", "fa", "he", "iw", "ps", "ku", "sd", "ug", "dv", "yi")

    private val featuredLanguages = listOf(
        WorldLanguage("en", "English", "English"),
        WorldLanguage("ha", "Hausa", "Hausa"),
        WorldLanguage("ar", "Arabic", "العربية", isRtl = true),
        WorldLanguage("fr", "French", "Français"),
        WorldLanguage("es", "Spanish", "Español"),
        WorldLanguage("yo", "Yoruba", "Èdè Yorùbá"),
        WorldLanguage("ig", "Igbo", "Asụsụ Igbo"),
        WorldLanguage("ff", "Fulah", "Fulfulde"),
        WorldLanguage("sw", "Swahili", "Kiswahili"),
        WorldLanguage("pt", "Portuguese", "Português"),
        WorldLanguage("hi", "Hindi", "हिन्दी"),
        WorldLanguage("zh", "Chinese", "中文"),
        WorldLanguage("ur", "Urdu", "اردو", isRtl = true),
        WorldLanguage("tr", "Turkish", "Türkçe"),
        WorldLanguage("de", "German", "Deutsch"),
        WorldLanguage("id", "Indonesian", "Bahasa Indonesia"),
        WorldLanguage("ja", "Japanese", "日本語"),
        WorldLanguage("ko", "Korean", "한국어"),
        WorldLanguage("ru", "Russian", "Русский"),
        WorldLanguage("so", "Somali", "Soomaali"),
        WorldLanguage("am", "Amharic", "አማርኛ")
    )

    val allWorldLanguages: List<WorldLanguage> by lazy {
        val featuredCodes = featuredLanguages.map { it.code }.toSet()
        val isoLanguages = Locale.getISOLanguages()
            .filter { it.isNotBlank() && it !in featuredCodes }
            .mapNotNull { code ->
                val loc = Locale(code)
                val english = loc.getDisplayLanguage(Locale.ENGLISH).trim()
                val native = loc.getDisplayLanguage(loc).trim().replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(loc) else it.toString()
                }
                if (english.isBlank() || english == code) null
                else WorldLanguage(
                    code = code,
                    englishName = english,
                    nativeName = native.ifBlank { english },
                    isRtl = code in RTL_CODES
                )
            }
            .sortedBy { it.englishName.lowercase() }

        featuredLanguages + isoLanguages
    }

    fun isRtlLanguage(code: String): Boolean {
        val normalized = code.lowercase().substringBefore("-").substringBefore("_")
        return normalized in RTL_CODES
    }

    fun layoutDirectionFor(code: String): LayoutDirection {
        return if (isRtlLanguage(code)) LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    fun presetStringsFor(code: String): AppStrings? {
        return when (code.lowercase()) {
            "en" -> AppStrings()
            "ha" -> AppStrings(
                navHome = "Gida",
                navShots = "Bidiyo",
                navFriends = "Abokai",
                navChat = "Hira",
                navTrueAi = "True AI",
                navProfile = "Bayani",
                navSettings = "Saituna",
                searchPlaceholder = "Nemo rubutu, mutane, labarai, bidiyo…",
                storiesTitle = "Labarai",
                storiesAdd = "Labarinka",
                createPostPlaceholder = "Raba gaskiyar lokaci da TrueBond…",
                actionPost = "Aika",
                actionLike = "So",
                actionLiked = "An So",
                actionComment = "Sharhi",
                actionShare = "Raba",
                actionTranslate = "Fassara",
                actionOriginal = "Asali",
                audiencePublic = "Jama'a",
                audienceFriends = "Abokai",
                audienceFriendsOfFriends = "Abokan Abokai",
                checkingSafety = "Ana duba tsaro…",
                settingsTitle = "Saituna",
                offlineTitle = "Ana Bukatar Intanet",
                offlineMessage = "TrueBond yana aiki ne kawai idan an kunna Data ko Wi-Fi domin kare lafiyar al'umma.",
                chatNewGroup = "Sabuwar Kungiya",
                chatVoiceMessage = "Sakon Murya",
                callVoice = "Kiran Murya",
                callVideo = "Kiran Bidiyo",
                trueAiModeAsk = "Tambayi AI",
                trueAiModeGenerate = "Kirkiri Hoto",
                trueAiModeEdit = "Gyara Hoto"
            )
            "ar" -> AppStrings(
                navHome = "الرئيسية",
                navShots = "لقطات",
                navFriends = "الأصدقاء",
                navChat = "الدردشة",
                navTrueAi = "True AI",
                navProfile = "الملف",
                navSettings = "الإعدادات",
                searchPlaceholder = "ابحث في المنشورات والأشخاص والقصص…",
                storiesTitle = "القصص",
                storiesAdd = "قصتك",
                createPostPlaceholder = "شارك لحظة حقيقية مع TrueBond…",
                actionPost = "نشر",
                actionLike = "إعجاب",
                actionLiked = "أعجبني",
                actionComment = "تعليق",
                actionShare = "مشاركة",
                actionTranslate = "ترجمة",
                actionOriginal = "الأصل",
                audiencePublic = "عام",
                audienceFriends = "الأصدقاء",
                audienceFriendsOfFriends = "أصدقاء الأصدقاء",
                checkingSafety = "جارٍ فحص الأمان…",
                settingsTitle = "الإعدادات",
                offlineTitle = "مطلوب اتصال بالإنترنت",
                offlineMessage = "يعمل TrueBond فقط عند تشغيل بيانات الهاتف أو Wi-Fi.",
                chatNewGroup = "مجموعة جديدة",
                chatVoiceMessage = "رسالة صوتية",
                callVoice = "مكالمة صوتية",
                callVideo = "مكالمة فيديو",
                trueAiModeAsk = "اسأل AI",
                trueAiModeGenerate = "إنشاء صورة",
                trueAiModeEdit = "تعديل صورة"
            )
            "fr" -> AppStrings(
                navHome = "Accueil",
                navShots = "Shots",
                navFriends = "Amis",
                navChat = "Messages",
                navTrueAi = "True AI",
                navProfile = "Profil",
                navSettings = "Paramètres",
                searchPlaceholder = "Rechercher publications, personnes, stories…",
                storiesTitle = "Stories",
                storiesAdd = "Votre Story",
                createPostPlaceholder = "Partagez un vrai moment avec TrueBond…",
                actionPost = "Publier",
                actionLike = "J'aime",
                actionLiked = "Aimé",
                actionComment = "Commenter",
                actionShare = "Partager",
                actionTranslate = "Traduire",
                actionOriginal = "Original",
                audiencePublic = "Public",
                audienceFriends = "Amis",
                audienceFriendsOfFriends = "Amis d'amis",
                checkingSafety = "Vérification de sécurité…",
                settingsTitle = "Paramètres",
                offlineTitle = "Connexion Internet requise",
                offlineMessage = "TrueBond fonctionne uniquement avec les données mobiles ou le Wi-Fi activés.",
                chatNewGroup = "Nouveau groupe",
                chatVoiceMessage = "Message vocal",
                callVoice = "Appel vocal",
                callVideo = "Appel vidéo",
                trueAiModeAsk = "Demander à l'IA",
                trueAiModeGenerate = "Créer une image",
                trueAiModeEdit = "Modifier l'image"
            )
            "es" -> AppStrings(
                navHome = "Inicio",
                navShots = "Shots",
                navFriends = "Amigos",
                navChat = "Chat",
                navTrueAi = "True AI",
                navProfile = "Perfil",
                navSettings = "Ajustes",
                searchPlaceholder = "Buscar publicaciones, personas, historias…",
                storiesTitle = "Historias",
                storiesAdd = "Tu Historia",
                createPostPlaceholder = "Comparte un momento real con TrueBond…",
                actionPost = "Publicar",
                actionLike = "Me gusta",
                actionLiked = "Te gusta",
                actionComment = "Comentar",
                actionShare = "Compartir",
                actionTranslate = "Traducir",
                actionOriginal = "Original",
                audiencePublic = "Público",
                audienceFriends = "Amigos",
                audienceFriendsOfFriends = "Amigos de amigos",
                checkingSafety = "Verificando seguridad…",
                settingsTitle = "Ajustes",
                offlineTitle = "Se requiere conexión a Internet",
                offlineMessage = "TrueBond solo funciona cuando los datos móviles o el Wi-Fi están activados.",
                chatNewGroup = "Nuevo grupo",
                chatVoiceMessage = "Mensaje de voz",
                callVoice = "Llamada de voz",
                callVideo = "Videollamada",
                trueAiModeAsk = "Preguntar a IA",
                trueAiModeGenerate = "Crear imagen",
                trueAiModeEdit = "Editar imagen"
            )
            else -> null
        }
    }
}

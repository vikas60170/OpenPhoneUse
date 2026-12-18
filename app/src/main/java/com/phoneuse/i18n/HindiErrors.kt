package com.phoneuse.i18n

/**
 * Hindi text for the model-call error messages (agent/ModelRetry.kt), the run's failure texts (AgentRunner),
 * and the setup banner and voice rows that explain them (ChatScreen, SettingsScreen).
 */
internal val hindiErrors: Map<String, String> = mapOf(
    "You've reached your model usage limit. Try again after it resets, or switch the model or sign-in in Settings." to
        "आपने मॉडल की उपयोग सीमा पूरी कर ली है। सीमा रीसेट होने के बाद फिर कोशिश करें, या सेटिंग्स में मॉडल या साइन-इन बदलें।",
    "The model is busy (rate limited). Please try again in a moment." to
        "मॉडल व्यस्त है (अनुरोध की सीमा पूरी)। कृपया थोड़ी देर बाद फिर कोशिश करें।",
    "This conversation got too long for the model. Please start a new chat." to
        "यह बातचीत मॉडल के लिए बहुत लंबी हो गई है। कृपया नई चैट शुरू करें।",
    "Couldn't reach the model. Check your internet connection and try again." to
        "मॉडल तक नहीं पहुँच सका। अपना इंटरनेट कनेक्शन जाँचें और फिर कोशिश करें।",
    "The model's answer was cut off. Please try again." to
        "मॉडल का जवाब बीच में कट गया। कृपया फिर कोशिश करें।",
    "The model's answer couldn't be read. Please try again." to
        "मॉडल का जवाब पढ़ा नहीं जा सका। कृपया फिर कोशिश करें।",
    // A run that cannot start, or that fails: the same sentences the chat stores as the answer.
    "Sign in or add an API key in Settings" to "सेटिंग्स में साइन इन करें या API कुंजी जोड़ें",
    "Something went wrong" to "कुछ गड़बड़ हो गई",
    "Stopped" to "रोका गया",
    "Accessibility service was turned off" to "एक्सेसिबिलिटी सेवा बंद हो गई",
    "Please turn on the accessibility service" to "कृपया एक्सेसिबिलिटी सेवा चालू करें",
    // The setup banner: no provider yet, and where to fix it.
    "No AI provider is set up yet" to "अभी कोई AI प्रदाता सेट नहीं है",
    "Add your key in Settings to get answers" to "जवाब पाने के लिए सेटिंग्स में अपनी कुंजी जोड़ें",
    "Open Settings" to "सेटिंग्स खोलें",
    "Provider: " to "प्रदाता: ",
    "Change the key in Settings" to "सेटिंग्स में कुंजी बदलें",
    // Settings rows for the language and the voice that reads replies.
    "Language" to "भाषा",
    "Read answers with" to "जवाब किस आवाज़ में पढ़ें",
    "Read answers aloud" to "जवाब ज़ोर से पढ़ें",
    "Gemini voice" to "Gemini आवाज़",
    "Offline voice" to "ऑफ़लाइन आवाज़",
    "Phone voice" to "फ़ोन की आवाज़",
    "Downloading the offline voice. It takes a minute." to "ऑफ़लाइन आवाज़ डाउनलोड हो रही है। इसमें एक मिनट लगेगा।",
    "Offline voice ready" to "ऑफ़लाइन आवाज़ तैयार है",
    "Couldn't download the offline voice" to "ऑफ़लाइन आवाज़ डाउनलोड नहीं हो सकी",
)

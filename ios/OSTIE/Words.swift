import Foundation

/// The words the iPhone shows, from `en.lproj` and `fr.lproj`, in the phone's language. A text Android has too sits
/// under Android's key with Android's words; the iPhone's own keys start with `ios_` (`IphoneWordsTest` checks both).
func tr(_ key: String, _ args: CVarArg...) -> String {
    let text = NSLocalizedString(key, comment: "")
    return args.isEmpty ? text : String(format: text, arguments: args)
}

/// "1 point", "3 points": Android's plurals, as `key_one` and `key_other`. French says "0 point".
func trN(_ key: String, _ n: Int) -> String {
    tr(n == 1 || (n == 0 && wordsLanguage == "fr") ? "\(key)_one" : "\(key)_other", n)
}

/// The language the words are shown in: the phone's, when OSTIE has it.
let wordsLanguage = Bundle.main.preferredLocalizations.first ?? "en"

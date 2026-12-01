import SwiftUI
import UIKit

// TAB-17 probe: an ios-only change, never merged.

extension View {
    /// The app's look from the design tokens, applied once at the root like Android's `TableTalkTheme`.
    ///
    /// The tokens define light colours only, so the app stays light in dark mode too, as on Android.
    func tableTalkTheme() -> some View {
        environment(\.colorScheme, .light).tint(Tokens.colorPrimary)
    }

    /// Text in the `type.body` design token: participant names and button labels.
    func typeBody() -> some View {
        // SwiftUI has no line height, so the extra leading goes between lines and, split in two,
        // around a single line. The system font matches the token's sans-serif family.
        let leading = Tokens.typeBodyLineHeight - UIFont.systemFont(ofSize: Tokens.typeBodySize).lineHeight
        return font(Tokens.typeBody)
            .tracking(Tokens.typeBodyLetterSpacing)
            .lineSpacing(leading)
            .padding(.vertical, leading / 2)
    }
}

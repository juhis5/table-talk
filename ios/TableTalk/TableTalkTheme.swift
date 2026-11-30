import SwiftUI

extension View {
    /// Text in the `type.body` design token: participant names and button labels.
    func typeBody() -> some View {
        font(Tokens.typeBody).tracking(Tokens.typeBodyLetterSpacing)
    }
}

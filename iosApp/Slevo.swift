import SlevoCompose
import SwiftUI

/// 共有Compose画面をSwiftUIのアプリから表示する。
private struct SlevoComposeHost: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.mainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

/// 共有画面を載せるiOSアプリの起動部分。
@main
struct Slevo: App {
    var body: some Scene {
        WindowGroup {
            SlevoComposeHost().ignoresSafeArea()
        }
    }
}

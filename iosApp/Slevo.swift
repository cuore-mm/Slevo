import SlevoShared
import SwiftUI

/// 検証用の起動引数 -datURL を共通モジュールの画面に渡す。
private struct Reader: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        ReaderKt.readerController(initialUrl: UserDefaults.standard.string(forKey: "datURL") ?? "")
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

/// Compose側でセーフエリアとキーボードの余白を管理するiOSアプリ。
@main
struct Slevo: App {
    var body: some Scene {
        WindowGroup {
            Reader().ignoresSafeArea()
                #if DEBUG
                .task {
                    guard let phase = ProcessInfo.processInfo.environment["SLEVO_POST_PROBE"] else { return }
                    do {
                        try await PostProbeKt.runPostProbe(confirmation: phase == "confirm")
                    } catch {
                        print("投稿検証失敗: \(error)")
                    }
                }
                #endif
        }
    }
}

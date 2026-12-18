import SlevoShared
import SwiftUI

/// 検証用の起動引数 -datURL を共通モジュールの画面に渡す。
private struct Reader: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let defaults = UserDefaults.standard
        #if DEBUG
        let verifyBrowsing = defaults.bool(forKey: "verifyBoardBrowsing")
        #else
        let verifyBrowsing = false
        #endif
        return ReaderKt.readerController(
            initialUrl: defaults.string(forKey: "datURL") ?? "",
            verifyBoardBrowsing: verifyBrowsing
        )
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
                    let environment = ProcessInfo.processInfo.environment
                    if let phase = environment["SLEVO_STORAGE_PROBE"],
                       let token = environment["SLEVO_STORAGE_TOKEN"] {
                        await verifyStorage(phase: phase, token: token)
                        return
                    }
                    guard let phase = environment["SLEVO_POST_PROBE"] else { return }
                    do {
                        try await PostProbeKt.runPostProbe(confirmation: phase == "confirm")
                    } catch {
                        print("投稿検証失敗: \(error)")
                    }
                }
                #endif
        }
    }

    #if DEBUG
    /// 検証用ディレクトリを用意し、保存処理が完了した時点で実行元に通知する。
    private func verifyStorage(phase: String, token: String) async {
        do {
            let directory = URL.applicationSupportDirectory.appending(path: "StorageProbe")
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            try await StorageProbeKt.runStorageProbe(directory: directory.path, phase: phase, token: token)
            print("SLEVO_STORAGE_OK \(phase) \(token)")
        } catch {
            print("SLEVO_STORAGE_ERROR \(error)")
        }
        fflush(stdout)
    }
    #endif
}

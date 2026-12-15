import SwiftUI
import OpenNoiseShared

@MainActor
final class OpenNoiseStore: ObservableObject {
    let bridge = IosOpenNoiseBridge()
    @Published var state: IosUiState
    private var cancelObserve: (() -> Void)?

    init() {
        self.state = bridge.currentState()
        self.cancelObserve = bridge.observeState { [weak self] newState in
            DispatchQueue.main.async {
                self?.state = newState
            }
        }
    }

    deinit {
        cancelObserve?()
    }
}

struct MapCanvasRepresentable: UIViewControllerRepresentable {
    let bridge: IosOpenNoiseBridge

    func makeUIViewController(context: Context) -> UIViewController {
        IosBridgeKt.MapCanvasViewController(bridge: bridge)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

extension Color {
    init(argb: Int32) {
        let unsigned = UInt32(bitPattern: argb)
        let alpha = Double((unsigned >> 24) & 0xFF) / 255.0
        let red = Double((unsigned >> 16) & 0xFF) / 255.0
        let green = Double((unsigned >> 8) & 0xFF) / 255.0
        let blue = Double(unsigned & 0xFF) / 255.0
        self.init(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }
}

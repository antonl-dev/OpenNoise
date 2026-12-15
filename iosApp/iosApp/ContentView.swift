import SwiftUI
import OpenNoiseShared

enum AppTab: Hashable {
    case map, era, saved, settings
}

struct ContentView: View {
    @StateObject private var store = OpenNoiseStore()
    @State private var selectedTab: AppTab = .map
    @State private var showHistory = false
    @State private var showNearbySheet = false
    @State private var showClientPicker = false
    @State private var toastMessage: String?

    private var preferredScheme: ColorScheme? {
        switch store.state.settings.themeMode {
        case .dark: return .dark
        case .light: return .light
        default: return nil
        }
    }

    private var updateVersion: String? { store.state.availableUpdateVersion }
    private var updateUrl: String? { store.state.availableUpdateUrl }

    var body: some View {
        TabView(selection: $selectedTab) {
            MapTabView(
                store: store,
                showHistory: $showHistory,
                showNearbySheet: $showNearbySheet,
                showClientPicker: $showClientPicker,
                toastMessage: $toastMessage
            )
            .tabItem {
                Label("Map", systemImage: "map")
            }
            .tag(AppTab.map)

            EraTabView(store: store, selectedTab: $selectedTab)
                .tabItem {
                    Label(
                        store.state.settings.eraFilter == .all ? "Era" : store.state.settings.eraFilter.label,
                        systemImage: "hourglass"
                    )
                }
                .tag(AppTab.era)

            SavedTabView(store: store, selectedTab: $selectedTab)
                .tabItem {
                    Label("Saved", systemImage: "heart")
                }
                .tag(AppTab.saved)

            SettingsTabView(store: store)
                .tabItem {
                    Label("Settings", systemImage: "gearshape")
                }
                .tag(AppTab.settings)
        }
        .preferredColorScheme(preferredScheme)
        .sheet(isPresented: $showNearbySheet) {
            NearbyGenresSheet(store: store, isPresented: $showNearbySheet)
                .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: $showClientPicker) {
            ClientPickerSheet(store: store, isPresented: $showClientPicker)
                .presentationDetents([.medium])
        }
        .alert(
            "Update Available",
            isPresented: Binding(
                get: { updateVersion != nil },
                set: { if !$0, let version = updateVersion { store.bridge.dismissUpdatePrompt(version: version) } }
            )
        ) {
            if let version = updateVersion, let url = updateUrl {
                Button("Download") {
                    store.bridge.dismissUpdatePrompt(version: version)
                    store.bridge.openExternal(url: url)
                }
                Button("Later", role: .cancel) {
                    store.bridge.dismissUpdatePrompt(version: version)
                }
            }
        } message: {
            if let version = updateVersion {
                Text("OpenNoise v\(version) is out (you're on v\(store.state.currentVersion)).")
            }
        }
    }
}

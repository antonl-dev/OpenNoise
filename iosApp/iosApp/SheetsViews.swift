import SwiftUI
import OpenNoiseShared

struct EraTabView: View {
    @ObservedObject var store: OpenNoiseStore
    @Binding var selectedTab: AppTab

    var body: some View {
        NavigationStack {
            List {
                Section("Filter Map by Era") {
                    ForEach(store.state.allEras, id: \.name) { era in
                        Button {
                            store.bridge.updateEraFilter(era: era)
                            selectedTab = .map
                        } label: {
                            HStack {
                                Text(era.label)
                                    .foregroundStyle(.primary)
                                Spacer()
                                if store.state.settings.eraFilter == era {
                                    Image(systemName: "checkmark")
                                        .foregroundStyle(.blue)
                                        .fontWeight(.semibold)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Era")
        }
    }
}

struct SavedTabView: View {
    @ObservedObject var store: OpenNoiseStore
    @Binding var selectedTab: AppTab
    @State private var filterText = ""

    private var favoriteGenres: [Genre] {
        let favs = store.state.favoriteNames
        return store.state.genres
            .filter { favs.contains($0.name) }
            .filter { filterText.isEmpty || $0.name.localizedCaseInsensitiveContains(filterText) }
    }

    var body: some View {
        NavigationStack {
            Group {
                if store.state.favoriteNames.isEmpty {
                    ContentUnavailableView(
                        "No Saved Genres",
                        systemImage: "heart",
                        description: Text("Tap the heart icon on any genre to save it here.")
                    )
                } else {
                    List {
                        ForEach(favoriteGenres, id: \.name) { genre in
                            Button {
                                store.bridge.selectGenre(genre: genre, centerCamera: true)
                                selectedTab = .map
                            } label: {
                                HStack(spacing: 12) {
                                    Circle()
                                        .fill(Color(argb: genre.colorArgb))
                                        .frame(width: 12, height: 12)
                                    Text(genre.name)
                                        .foregroundStyle(.primary)
                                }
                            }
                            .swipeActions {
                                Button("Remove", role: .destructive) {
                                    store.bridge.toggleFavorite(genre: genre)
                                }
                            }
                        }
                    }
                    .searchable(text: $filterText, prompt: "Filter saved genres")
                }
            }
            .navigationTitle("Saved")
        }
    }
}

struct SettingsTabView: View {
    @ObservedObject var store: OpenNoiseStore

    private var settings: AppSettings { store.state.settings }

    var body: some View {
        NavigationStack {
            Form {
                Section("Appearance") {
                    Picker(
                        "Theme",
                        selection: Binding(
                            get: { settings.themeMode },
                            set: { store.bridge.updateThemeMode(mode: $0) }
                        )
                    ) {
                        Text("System").tag(ThemeMode.system)
                        Text("Dark").tag(ThemeMode.dark)
                        Text("Light").tag(ThemeMode.light)
                    }
                    .pickerStyle(.segmented)

                    Toggle(
                        "Show Background Dots",
                        isOn: Binding(
                            get: { settings.showBackgroundDots },
                            set: { store.bridge.updateShowDots(enabled: $0) }
                        )
                    )
                    Toggle(
                        "Large Labels",
                        isOn: Binding(
                            get: { settings.largeLabels },
                            set: { store.bridge.updateLargeLabels(enabled: $0) }
                        )
                    )
                }

                Section("Playback & Startup") {
                    Picker(
                        "On Startup",
                        selection: Binding(
                            get: { settings.startupMode },
                            set: { store.bridge.updateStartupMode(mode: $0) }
                        )
                    ) {
                        Text("Overview").tag(StartupMode.overview)
                        Text("Last").tag(StartupMode.last)
                        Text("Random").tag(StartupMode.random)
                    }

                    Picker(
                        "Audio Source",
                        selection: Binding(
                            get: { settings.previewSource },
                            set: { store.bridge.updatePreviewSource(source: $0) }
                        )
                    ) {
                        Text(PreviewSource.itunesFirst.label).tag(PreviewSource.itunesFirst)
                        Text(PreviewSource.deezerFirst.label).tag(PreviewSource.deezerFirst)
                        Text(PreviewSource.itunesOnly.label).tag(PreviewSource.itunesOnly)
                        Text(PreviewSource.deezerOnly.label).tag(PreviewSource.deezerOnly)
                    }

                    Toggle(
                        "Auto-Play Previews",
                        isOn: Binding(
                            get: { settings.autoPlayOnTap },
                            set: { store.bridge.updateAutoPlay(enabled: $0) }
                        )
                    )
                }

                Section("Performance") {
                    Picker(
                        "Animations",
                        selection: Binding(
                            get: { settings.performanceMode },
                            set: { store.bridge.updatePerformanceMode(mode: $0) }
                        )
                    ) {
                        Text("Auto").tag(PerformanceMode.auto_)
                        Text("Smooth").tag(PerformanceMode.smooth)
                        Text("Full").tag(PerformanceMode.full)
                    }
                    .pickerStyle(.segmented)
                }

                Section("About") {
                    HStack {
                        Text("Version")
                        Spacer()
                        Text(store.state.currentVersion)
                            .foregroundStyle(.secondary)
                    }

                    Button {
                        store.bridge.checkForUpdates()
                    } label: {
                        HStack {
                            Text("Check for Updates")
                            Spacer()
                            if store.state.isCheckingUpdate {
                                ProgressView()
                            }
                        }
                    }

                    Button("GitHub Repository") {
                        store.bridge.openExternal(url: "https://github.com/antonl-dev/OpenNoise")
                    }
                }
            }
            .navigationTitle("Settings")
        }
    }
}

struct NearbyGenresSheet: View {
    @ObservedObject var store: OpenNoiseStore
    @Binding var isPresented: Bool

    var body: some View {
        NavigationStack {
            List(store.state.nearbyGenres, id: \.name) { neighbor in
                Button {
                    isPresented = false
                    store.bridge.selectGenre(genre: neighbor, centerCamera: true)
                } label: {
                    HStack(spacing: 12) {
                        Circle()
                            .fill(Color(argb: neighbor.colorArgb))
                            .frame(width: 10, height: 10)
                        Text(neighbor.name)
                            .foregroundStyle(.primary)
                    }
                }
            }
            .navigationTitle("Nearby Genres")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Done") { isPresented = false }
                }
            }
        }
    }
}

struct ClientPickerSheet: View {
    @ObservedObject var store: OpenNoiseStore
    @Binding var isPresented: Bool

    private var clients: [MusicClient] {
        let installed = store.state.installedClients
        return installed.isEmpty ? [.appleMusic, .spotify, .ytMusic] : installed
    }

    private var songQuery: String {
        if let track = store.state.previewTrack {
            return "\(track.trackName) \(track.artistName)"
        }
        return store.state.selectedGenre?.name ?? ""
    }

    var body: some View {
        NavigationStack {
            List(clients, id: \.name) { client in
                Button {
                    isPresented = false
                    store.bridge.updateDefaultClient(client: client)
                    store.bridge.openClient(client: client, query: songQuery)
                } label: {
                    Label(client.label, systemImage: "music.note")
                }
            }
            .navigationTitle("Open in App")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { isPresented = false }
                }
            }
        }
    }
}

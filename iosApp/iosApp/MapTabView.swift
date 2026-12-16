import SwiftUI
import OpenNoiseShared

struct MapTabView: View {
    @ObservedObject var store: OpenNoiseStore
    @Binding var showHistory: Bool
    @Binding var showNearbySheet: Bool
    @Binding var showClientPicker: Bool
    @Binding var toastMessage: String?
    @FocusState private var searchFocused: Bool

    private var genres: [Genre] { store.state.genres }
    private var dropdownItems: [Genre] {
        if !store.state.searchQuery.trimmingCharacters(in: .whitespaces).isEmpty {
            return store.state.searchResults
        }
        return showHistory ? store.state.historyGenres : []
    }

    var body: some View {
        GeometryReader { geo in
            let isLandscape = geo.size.width > geo.size.height
            ZStack {
                MapCanvasRepresentable(bridge: store.bridge)
                    .ignoresSafeArea()
                    .onTapGesture {
                        searchFocused = false
                        showHistory = false
                    }

                VStack(spacing: 0) {
                    searchOverlay
                        .frame(maxWidth: isLandscape ? 380 : .infinity)
                        .frame(maxWidth: .infinity, alignment: isLandscape ? .leading : .center)
                        .padding(.horizontal, 16)
                        .padding(.top, 8)

                    Spacer()

                    if let toast = toastMessage {
                        Text(toast)
                            .font(.footnote.weight(.medium))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(.ultraThinMaterial, in: Capsule())
                            .padding(.bottom, 8)
                    }

                    if let genre = store.state.selectedGenre {
                        MiniPlayerOverlayView(
                            store: store,
                            genre: genre,
                            showNearbySheet: $showNearbySheet,
                            showClientPicker: $showClientPicker,
                            onShowToast: { msg in
                                toastMessage = msg
                                DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                                    if toastMessage == msg { toastMessage = nil }
                                }
                            }
                        )
                        .frame(maxWidth: isLandscape ? 380 : .infinity)
                        .frame(maxWidth: .infinity, alignment: isLandscape ? .trailing : .center)
                        .padding(.horizontal, 16)
                        .padding(.bottom, 10)
                    } else {
                        floatingButtons
                    }
                }
            }
        }
    }

    private var floatingButtons: some View {
        HStack {
            Spacer()
            VStack(spacing: 12) {
                Button {
                    store.bridge.toggleGlobeMode()
                } label: {
                    Image(systemName: store.state.isGlobeMode ? "map" : "globe")
                        .font(.title3.weight(.medium))
                        .foregroundStyle(store.state.isGlobeMode ? .blue : .primary)
                        .frame(width: 48, height: 48)
                        .background(.ultraThinMaterial, in: Circle())
                }
                Button {
                    searchFocused = false
                    showHistory = false
                    store.bridge.jumpToRandomGenre()
                } label: {
                    Image(systemName: "shuffle")
                        .font(.title3.weight(.medium))
                        .foregroundStyle(.primary)
                        .frame(width: 48, height: 48)
                        .background(.ultraThinMaterial, in: Circle())
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 14)
    }

    private var searchOverlay: some View {
        VStack(spacing: 8) {
            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(.secondary)
                TextField(
                    "Search \(genres.count) genres...",
                    text: Binding(
                        get: { store.state.searchQuery },
                        set: { store.bridge.updateSearchQuery(query: $0) }
                    )
                )
                .focused($searchFocused)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()

                if !store.state.searchQuery.isEmpty {
                    Button {
                        store.bridge.updateSearchQuery(query: "")
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(.secondary)
                    }
                }
                Button {
                    searchFocused = false
                    showHistory.toggle()
                } label: {
                    Image(systemName: "clock.arrow.circlepath")
                        .foregroundStyle(showHistory ? .primary : .secondary)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(.white.opacity(0.16), lineWidth: 0.5)
            )

            if !dropdownItems.isEmpty {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        ForEach(dropdownItems, id: \.name) { genre in
                            Button {
                                searchFocused = false
                                showHistory = false
                                store.bridge.updateSearchQuery(query: "")
                                store.bridge.selectGenre(genre: genre, centerCamera: true)
                            } label: {
                                HStack(spacing: 10) {
                                    Circle()
                                        .fill(Color(argb: genre.colorArgb))
                                        .frame(width: 10, height: 10)
                                    Text(genre.name)
                                        .foregroundStyle(.primary)
                                        .lineLimit(1)
                                    Spacer()
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 11)
                            }
                            Divider().padding(.leading, 34)
                        }
                    }
                }
                .frame(maxHeight: 240)
                .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
        }
    }
}

private struct MiniPlayerOverlayView: View {
    @ObservedObject var store: OpenNoiseStore
    let genre: Genre
    @Binding var showNearbySheet: Bool
    @Binding var showClientPicker: Bool
    let onShowToast: (String) -> Void
    @State private var isScrubbing = false
    @State private var scrubFraction: CGFloat = 0

    private var pickerClients: [MusicClient] {
        let installed = store.state.installedClients
        return installed.isEmpty ? [.appleMusic, .spotify, .ytMusic] : installed
    }

    private var activeClient: MusicClient {
        if let def = store.state.settings.defaultClient, pickerClients.contains(def) {
            return def
        }
        return pickerClients.first ?? .appleMusic
    }

    private var songQuery: String {
        if let track = store.state.previewTrack {
            return "\(track.trackName) \(track.artistName)"
        }
        return genre.name
    }

    private var isFavorite: Bool {
        store.state.favoriteNames.contains(genre.name)
    }

    var body: some View {
        VStack(spacing: 8) {
            actionPillsRow
            playerCard
        }
    }

    private var actionPillsRow: some View {
        HStack(spacing: 8) {
            Button {
                if store.bridge.isSelectedOnGlobe() {
                    store.bridge.centerOnGenre(genre: genre)
                } else {
                    onShowToast("\(genre.name) is only on the 2D map")
                }
            } label: {
                HStack(spacing: 4) {
                    Text(genre.name)
                        .font(.subheadline.weight(.medium))
                        .lineLimit(1)
                    if !store.bridge.isSelectedOnGlobe() {
                        Text("2D")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .fixedSize()
                    }
                    Image(systemName: "chevron.right")
                        .font(.caption.weight(.semibold))
                        .fixedSize()
                }
                .foregroundStyle(.primary)
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
                .background(.ultraThinMaterial, in: Capsule())
            }
            .buttonStyle(.plain)

            Spacer(minLength: 0)

            Button {
                store.bridge.toggleGlobeMode()
            } label: {
                Image(systemName: "globe")
                    .foregroundStyle(store.state.isGlobeMode ? .blue : .primary)
                    .frame(width: 40, height: 40)
                    .background(.ultraThinMaterial, in: Circle())
            }

            Button {
                store.bridge.openClient(client: activeClient, query: songQuery)
            } label: {
                Image(systemName: "music.note")
                    .foregroundStyle(.primary)
                    .frame(width: 40, height: 40)
                    .background(.ultraThinMaterial, in: Circle())
            }

            Button {
                store.bridge.jumpToRandomGenre()
            } label: {
                Image(systemName: "shuffle")
                    .foregroundStyle(.primary)
                    .frame(width: 40, height: 40)
                    .background(.ultraThinMaterial, in: Circle())
            }
        }
    }

    private var playerCard: some View {
        ZStack(alignment: .bottom) {
            HStack(spacing: 12) {
                artworkView
                    .frame(width: 64, height: 64)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                VStack(alignment: .leading, spacing: 4) {
                    Text(store.state.previewTrack?.trackName ?? genre.name)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)

                    Text(subtitleText)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)

                    transportRow
                }
            }
            .padding(10)

            if store.state.previewTrack != nil {
                seekableProgressLine
            }
        }
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(.white.opacity(0.16), lineWidth: 0.5)
        )
    }

    private var seekableProgressLine: some View {
        GeometryReader { proxy in
            let width = max(proxy.size.width, 1)
            let progress = isScrubbing
                ? scrubFraction
                : CGFloat(min(max(store.state.playbackProgress, 0), 1))
            ZStack(alignment: .bottomLeading) {
                Color.clear
                ZStack(alignment: .leading) {
                    Color.primary.opacity(0.18)
                    Color.primary
                        .frame(width: width * progress)
                        .animation(isScrubbing ? nil : .linear(duration: 0.06), value: progress)
                }
                .frame(height: isScrubbing ? 11 : 3.5)
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        if !isScrubbing {
                            withAnimation(.easeOut(duration: 0.14)) {
                                isScrubbing = true
                            }
                        }
                        scrubFraction = min(max(value.location.x / width, 0), 1)
                    }
                    .onEnded { value in
                        let finalFraction = min(max(value.location.x / width, 0), 1)
                        withAnimation(.easeOut(duration: 0.14)) {
                            isScrubbing = false
                        }
                        store.bridge.seekPreviewTo(fraction: Float(finalFraction))
                    }
            )
        }
        .frame(height: 16)
    }

    private var transportRow: some View {
        HStack(spacing: 18) {
            Button {
                store.bridge.toggleFavorite(genre: genre)
            } label: {
                Image(systemName: isFavorite ? "heart.fill" : "heart")
                    .foregroundStyle(isFavorite ? .red : .primary)
            }

            Button {
                store.bridge.previousTrack()
            } label: {
                Image(systemName: "backward.fill")
            }
            .disabled(store.state.previewTrackCount <= 1)

            Button {
                store.bridge.togglePlayPause()
            } label: {
                if store.state.isLoadingPreview {
                    ProgressView()
                        .tint(.primary)
                        .controlSize(.small)
                        .frame(width: 28, height: 28)
                } else {
                    Image(systemName: store.state.isPlaying ? "pause.fill" : "play.fill")
                        .font(.title3)
                        .foregroundStyle(.primary)
                        .frame(width: 28, height: 28)
                }
            }
            .buttonStyle(.plain)

            Button {
                store.bridge.nextTrack()
            } label: {
                Image(systemName: "forward.fill")
            }
            .disabled(store.state.previewTrackCount <= 1)

            Spacer()

            Menu {
                if !store.state.nearbyGenres.isEmpty {
                    Button("Nearby genres", systemImage: "dot.radiowaves.left.and.right") {
                        showNearbySheet = true
                    }
                }
                if store.state.previewTrack != nil {
                    Button("Search genre in \(activeClient.label)", systemImage: "magnifyingglass") {
                        store.bridge.openClient(client: activeClient, query: genre.name)
                    }
                }
                if pickerClients.count > 1 {
                    Button("Switch music app", systemImage: "music.note.list") {
                        showClientPicker = true
                    }
                }
                Divider()
                Button("Close", systemImage: "xmark", role: .destructive) {
                    store.bridge.clearSelection()
                }
            } label: {
                Image(systemName: "ellipsis")
                    .foregroundStyle(.secondary)
                    .padding(6)
            }
        }
        .foregroundStyle(.primary)
        .padding(.top, 2)
    }

    private var subtitleText: String {
        if store.state.isLoadingPreview { return "Loading preview..." }
        if let artist = store.state.previewTrack?.artistName { return artist }
        return "No preview available"
    }

    @ViewBuilder
    private var artworkView: some View {
        if let urlStr = store.state.previewTrack?.artworkUrl, let url = URL(string: urlStr) {
            AsyncImage(url: url) { phase in
                if let image = phase.image {
                    image.resizable().scaledToFill()
                } else {
                    artworkPlaceholder
                }
            }
        } else {
            artworkPlaceholder
        }
    }

    private var artworkPlaceholder: some View {
        ZStack {
            Color(argb: genre.colorArgb).opacity(0.25)
            Image(systemName: "music.note")
                .foregroundStyle(Color(argb: genre.colorArgb))
        }
    }
}

import OstieCore
import SwiftUI
import UniformTypeIdentifiers

/// The maps screen, as Android's (U1, D-82): *My maps*, the maps on the phone, the one shown first on top; *Download*,
/// the catalogue's regions in their tree. *Open a file* takes a map, an MBTiles file or a map source file from Files.
// shortcut: a plain iOS sheet with lists, until the interface of the mock-up comes to iPhone (iP6).
struct MapsSheet: View {
    @ObservedObject private var downloads = Downloads.shared
    @Environment(\.dismiss) private var dismiss
    @State private var mine = true
    @State private var path: [String] = []
    @State private var index = MapFolder.index()
    @State private var picking = false
    @State private var deleting: InstalledMap?
    /// Opened by *Keep the map* of the wheel: on *Download*, with a line saying what to do.
    var download = false
    var notice: String?

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // In the sheet, not in the bar: iOS draws the bar's buttons in grey glass, which red night cannot redden (D-74).
                HStack {
                    if !mine, !path.isEmpty { Button("Back") { path.removeLast() } } else { Button("Close") { dismiss() } }
                    Spacer()
                    Button("Open a file") { picking = true }
                }
                .padding(.horizontal).padding(.bottom, 6)
                Picker("", selection: $mine) {
                    Text("My maps").tag(true)
                    Text("Download").tag(false)
                }
                .pickerStyle(.segmented).padding(.horizontal)
                if let notice {
                    Text(notice).font(.callout).frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal).padding(.top, 6)
                }
                if let message = downloads.message {
                    Text(message).font(.callout).frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal).padding(.top, 6)
                }
                List { mine ? AnyView(myMaps) : AnyView(regions) }
            }
            .navigationTitle(mine || path.isEmpty ? "Maps" : path.map(Self.groupName).joined(separator: " › "))
            .navigationBarTitleDisplayMode(.inline)
        }
        .fileImporter(isPresented: $picking, allowedContentTypes: [.item]) { result in
            if case let .success(url) = result { Import.open(url) }
        }
        .alert("Delete the map \(deleting?.name ?? "")?", isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } })) {
            Button("Delete", role: .destructive) { if let map = deleting { MapFolder.delete(map.stem) } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Its names, relief and contour lines go with it. A ready-made region can be downloaded again.")
        }
        .onReceive(NotificationCenter.default.publisher(for: .mapsChanged)) { _ in index = MapFolder.index() }
        .onAppear {
            if downloads.catalogue == nil { downloads.readCatalogue() }
            // A phone with no map opens on what it can get.
            if index.maps.isEmpty || download || UserDefaults.standard.string(forKey: "maps") == "download" { mine = false }
        }
    }

    @ViewBuilder private var myMaps: some View {
        ForEach(Array(index.maps.enumerated()), id: \.element.stem) { i, map in
            let parts = MapFolder.parts(map.stem)
            let entry = downloads.catalogue?.regions.first { $0.id == map.regionId && map.regionId != nil }
            let missing = map.missing(present: parts.present)
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(map.name)
                    Text(([Self.size(parts.bytes)] + (i == 0 ? ["Shown first"] : []) + (missing.isEmpty ? [] : ["Missing: \(missing.joined(separator: ", "))"]))
                        .joined(separator: " · ")).font(.footnote).foregroundStyle(.secondary)
                }
                Spacer()
                if let entry, map.updateAvailable(entry: entry) {
                    progressOr(entry) { Button("Update · \(Self.size(entry.downloadBytes))") { downloads.start(entry) }.buttonStyle(.bordered) }
                }
            }
            .frame(minHeight: 44)
            .contentShape(Rectangle())
            .onTapGesture { if i > 0 { MapFolder.putOnTop(map.stem) } }
            .swipeActions { Button("Delete", role: .destructive) { deleting = map } }
            .accessibilityHint(i > 0 ? "Shows this map first" : "")
        }
        Text("Free on the phone: \(Self.size(MapFolder.freeBytes())). Touch a map to show it first; swipe it left to delete it.")
            .font(.footnote).foregroundStyle(.secondary)
    }

    @ViewBuilder private var regions: some View {
        if let catalogue = downloads.catalogue {
            ForEach(Array(MapCatalogueKt.regionsUnder(regions: catalogue.regions, path: path).enumerated()), id: \.offset) { _, node in
                if let group = node as? RegionNodeGroup {
                    Button { path.append(group.id) } label: {
                        HStack { Text(Self.groupName(group.id)); Spacer(); Image(systemName: "chevron.right").foregroundStyle(.secondary) }
                            .frame(minHeight: 44).contentShape(Rectangle())
                    }
                    .foregroundStyle(.primary)
                } else if let entry = (node as? RegionNodeRegion)?.entry {
                    HStack {
                        Text(entry.name)
                        Spacer()
                        progressOr(entry) {
                            if index.maps.contains(where: { $0.regionId == entry.id && !$0.updateAvailable(entry: entry) }) {
                                Text("On the phone").foregroundStyle(.secondary)
                            } else {
                                Button("Download · \(Self.size(entry.downloadBytes))") { downloads.start(entry) }.buttonStyle(.bordered)
                            }
                        }
                    }
                    .frame(minHeight: 44)
                }
            }
            if path.isEmpty, !Sources.all().isEmpty {
                Section("From a map source") {
                    ForEach(Sources.all().compactMap { $0["name"] as? String }, id: \.self) { Text($0) }
                    Text("Cutting an area out of a source comes in a later version of the iPhone app.").font(.footnote).foregroundStyle(.secondary)
                }
            }
        } else if downloads.offline {
            Text("No connection: the ready-made regions show when the phone is online. Maps on the phone work without it.")
            Button("Try again") { downloads.readCatalogue() }
        } else {
            ProgressView()
        }
    }

    /// The download's progress and its *Cancel* while the region is on its way, `otherwise` the rest of the time.
    @ViewBuilder private func progressOr(_ entry: CatalogueEntry, @ViewBuilder otherwise: () -> some View) -> some View {
        if let progress = downloads.progress[entry.id] {
            if let progress { ProgressView(value: progress).frame(width: 120) } else { ProgressView() }
            Button("Cancel") { downloads.cancel(entry.id) }.buttonStyle(.borderless)
        } else {
            otherwise()
        }
    }

    static func size(_ bytes: Int64) -> String { ByteCountFormatter.string(fromByteCount: bytes, countStyle: .file) }

    /// The name of a group of the list of regions (D-82), as on Android; an id the app does not know, as written.
    // shortcut: English only, a copy of Android's names, until the iPhone app is translated.
    static func groupName(_ id: String) -> String {
        ["france": "France", "benelux": "Benelux", "belgium": "Belgium", "netherlands": "Netherlands", "luxembourg": "Luxembourg",
         "germany": "Germany", "switzerland": "Switzerland", "italy": "Italy", "spain": "Spain"][id] ?? id
    }
}

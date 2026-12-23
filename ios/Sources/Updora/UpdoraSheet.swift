#if canImport(SwiftUI)
import SwiftUI

public struct UpdoraSheet: View {
    public let appName: String
    public let currentVersion: String
    public let release: ReleaseAsset
    public let entries: [ChangelogEntry]
    public let onOpenUpdate: (URL) -> Void
    public let onDismiss: () -> Void

    public init(
        appName: String,
        currentVersion: String,
        release: ReleaseAsset,
        entries: [ChangelogEntry],
        onOpenUpdate: @escaping (URL) -> Void,
        onDismiss: @escaping () -> Void
    ) {
        self.appName = appName
        self.currentVersion = currentVersion
        self.release = release
        self.entries = entries
        self.onOpenUpdate = onOpenUpdate
        self.onDismiss = onDismiss
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(appName)
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("v\(currentVersion) -> v\(release.version)")
                        .font(.subheadline)
                        .foregroundColor(.white.opacity(0.72))
                }
                Spacer()
                Button("Close", action: onDismiss)
                    .foregroundColor(.white.opacity(0.72))
            }

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    ForEach(entries) { entry in
                        VStack(alignment: .leading, spacing: 8) {
                            Text("v\(entry.version)")
                                .font(.subheadline.bold())
                                .foregroundColor(.white)
                            ForEach(entry.sections) { section in
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(section.category.uppercased())
                                        .font(.caption.bold())
                                        .foregroundColor(.white.opacity(0.6))
                                    ForEach(section.items, id: \.self) { item in
                                        Text("- \(item)")
                                            .font(.footnote)
                                            .foregroundColor(.white.opacity(0.9))
                                    }
                                }
                            }
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color.white.opacity(0.06))
                        .cornerRadius(14)
                    }
                }
            }

            Button {
                if let url = release.pageUrl ?? release.downloadUrl {
                    onOpenUpdate(url)
                }
            } label: {
                Text("Update Now")
                    .font(.body.weight(.semibold))
                    .foregroundColor(.black)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(Color.white)
                    .cornerRadius(12)
            }
        }
        .padding(20)
        .background(Color(red: 0.03, green: 0.03, blue: 0.03))
    }
}
#endif

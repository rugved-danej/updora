// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "MacSample",
    platforms: [
        .macOS(.v13)
    ],
    dependencies: [
        .package(path: "../../sdks/apple/ios"),
        .package(path: "../../sdks/apple/macos")
    ],
    targets: [
        .executableTarget(
            name: "App",
            dependencies: [
                .product(name: "Updora", package: "ios"),
                .product(name: "UpdoraDesktop", package: "macos")
            ],
            path: "Sources/App"
        )
    ]
)

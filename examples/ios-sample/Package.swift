// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "IosSample",
    platforms: [
        .iOS(.v16),
        .macOS(.v13)
    ],
    products: [
        .executable(name: "App", targets: ["App"])
    ],
    dependencies: [
        .package(path: "../../sdks/apple/ios")
    ],
    targets: [
        .executableTarget(
            name: "App",
            dependencies: [.product(name: "Updora", package: "ios")],
            path: "Sources/App"
        )
    ]
)

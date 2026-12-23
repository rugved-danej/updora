// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "Updora",
    platforms: [
        .iOS(.v15),
        .macOS(.v13)
    ],
    products: [
        .library(
            name: "Updora",
            targets: ["Updora"]
        )
    ],
    targets: [
        .target(
            name: "Updora",
            path: "Sources/Updora"
        )
    ]
)

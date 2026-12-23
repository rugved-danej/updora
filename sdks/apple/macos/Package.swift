// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "UpdoraDesktop",
    platforms: [
        .macOS(.v13)
    ],
    products: [
        .library(
            name: "UpdoraDesktop",
            targets: ["UpdoraDesktop"]
        )
    ],
    dependencies: [
        .package(path: "../ios")
    ],
    targets: [
        .target(
            name: "UpdoraDesktop",
            dependencies: [
                .product(name: "Updora", package: "ios")
            ],
            path: "Sources/UpdoraDesktop"
        ),
        .testTarget(
            name: "UpdoraDesktopTests",
            dependencies: ["UpdoraDesktop", .product(name: "Updora", package: "ios")],
            path: "Tests/UpdoraDesktopTests"
        )
    ]
)

// SPDX-License-Identifier: MIT
import QtQuick
import org.kde.plasma.plasmoid

WallpaperItem {
    id: root
    objectName: "codexReserveLockWallpaper"
    function position(part, size, itemSize) {
        return Math.max(0, Math.min(size - itemSize, Math.round(size * part - itemSize / 2)))
    }

    LocalPhoto {
        anchors.fill: parent
        imageSetting: root.configuration ? (root.configuration.Image || "") : ""
    }
    ComputerLabel {
        id: deviceLabel
        scaleFactor: Math.max(0.25, Math.min(1.5, root.width / 3840, root.height / 2160))
        maxLabelWidth: root.width * 0.75
        anchors.right: parent.right
        anchors.bottom: parent.bottom
        anchors.margins: Math.round(50 * scaleFactor)
        width: implicitWidth
        height: implicitHeight
        visible: hasHostname
        z: 1
    }
    Item {
        id: ringGroup
        readonly property real scaleSetting: root.configuration ? Number(root.configuration.RingScale || 0.17) : 0.17
        width: Math.min(root.width, root.height) * Math.max(0.08, Math.min(0.30, scaleSetting))
        height: width + ringTitle.implicitHeight + 2
        x: root.position(root.configuration ? Number(root.configuration.PositionX) : 0.86, root.width, width)
        y: root.position(root.configuration ? Number(root.configuration.PositionY) : 0.20, root.height, height)

        Image {
            objectName: "codexReserveSoftBackdrop"
            anchors.centerIn: parent
            width: parent.width * 1.44
            height: parent.height * 1.40
            fillMode: Image.Stretch
            source: "soft-backdrop.svg"
            sourceSize: Qt.size(Math.ceil(width * Screen.devicePixelRatio), Math.ceil(height * Screen.devicePixelRatio))
            smooth: true
            visible: cachedRing.displayed >= 0
        }

        Text {
            id: ringTitle
            width: parent.width
            visible: cachedRing.displayed >= 0
            horizontalAlignment: Text.AlignHCenter
            text: "Codex"
            font.pixelSize: Math.max(9, Math.min(26, Math.round(parent.width * 0.15)))
            color: "white"
            style: Text.Outline
            styleColor: "#aa17212d"
        }
        RingCache {
            id: cachedRing
            objectName: "codexReserveLabelledRing"
            anchors.top: ringTitle.bottom
            anchors.topMargin: 2
            width: parent.width
            height: width
        }
    }
}

// SPDX-License-Identifier: MIT
import QtQuick
import QtQuick.Controls as QQC
import QtQuick.Dialogs
import QtQuick.Layouts

ColumnLayout {
    id: page

    // Plasma supplies these when embedding this settings page, before wiring
    // the cfg_* change signals to its Apply/save path.
    property var configDialog
    property var wallpaperConfiguration
    property string cfg_Image: ""
    property real cfg_PositionX: 0.86
    property real cfg_PositionY: 0.20
    property real cfg_RingScale: 0.17
    property real cfg_PositionXDefault: 0.86
    property real cfg_PositionYDefault: 0.20
    property real cfg_RingScaleDefault: 0.17

    function placeRing(x, y) {
        if (preview.width <= 0 || preview.height <= 0) return
        const rx = ringPosition.width / 2
        const ry = ringPosition.height / 2
        cfg_PositionX = Math.max(rx, Math.min(preview.width - rx, x)) / preview.width
        cfg_PositionY = Math.max(ry, Math.min(preview.height - ry, y)) / preview.height
    }

    FileDialog {
        id: chooseImage
        title: qsTr("Choose lock-screen photo")
        fileMode: FileDialog.OpenFile
        nameFilters: [qsTr("Photo files (*.jpg *.jpeg *.png *.webp *.avif *.bmp)"), qsTr("All files (*)")]
        onAccepted: page.cfg_Image = String(selectedFile)
    }
    QQC.Label {
        text: qsTr("Drag the ring to set its position. Choose Apply to keep the changes.")
        wrapMode: Text.WordWrap
        Layout.fillWidth: true
    }
    Item {
        id: preview
        Layout.fillWidth: true
        Layout.preferredHeight: Math.max(120, Math.min(330, width * 0.56))
        clip: true

        LocalPhoto { anchors.fill: parent; imageSetting: page.cfg_Image }
        Item {
            id: ringPosition
            width: Math.min(preview.width, preview.height) * page.cfg_RingScale
            height: width + previewTitle.implicitHeight + 2
            x: Math.max(0, Math.min(preview.width - width, preview.width * page.cfg_PositionX - width / 2))
            y: Math.max(0, Math.min(preview.height - height, preview.height * page.cfg_PositionY - height / 2))
            Image {
                objectName: "codexReserveSoftBackdrop"
                anchors.centerIn: parent
                width: parent.width * 1.44
                height: parent.height * 1.40
                fillMode: Image.Stretch
                source: "soft-backdrop.svg"
                sourceSize: Qt.size(Math.ceil(width * Screen.devicePixelRatio), Math.ceil(height * Screen.devicePixelRatio))
                smooth: true
            }

            Text {
                id: previewTitle
                width: parent.width
                horizontalAlignment: Text.AlignHCenter
                text: "Codex"
                font.pixelSize: Math.max(9, Math.min(26, Math.round(parent.width * 0.15)))
                color: "white"
                style: Text.Outline
                styleColor: "#aa17212d"
            }
            Rectangle {
                anchors.top: previewTitle.bottom
                anchors.topMargin: 2
                width: parent.width
                height: width
                radius: width / 2
                color: "#22101722"
                border.color: "#39e88b"
                border.width: Math.max(1, width / 19)
                QQC.Label { anchors.centerIn: parent; text: "+2"; color: "white"; font.pixelSize: Math.max(10, parent.width * 0.30) }
            }
            MouseArea {
                anchors.fill: parent
                cursorShape: pressed ? Qt.ClosedHandCursor : Qt.OpenHandCursor
                onPositionChanged: (mouse) => {
                    if (!pressed) return
                    const p = mapToItem(preview, mouse.x, mouse.y)
                    page.placeRing(p.x, p.y)
                }
            }
        }
    }
    RowLayout {
        Layout.fillWidth: true
        QQC.Button { text: qsTr("Choose photo…"); onClicked: chooseImage.open() }
        QQC.Button { text: qsTr("Use default"); enabled: !!page.cfg_Image; onClicked: page.cfg_Image = "" }
        QQC.Label {
            text: page.cfg_Image ? qsTr("Using a selected photo") : qsTr("Using Plasma’s default photo")
            elide: Text.ElideRight
            Layout.fillWidth: true
        }
    }
    RowLayout {
        Layout.fillWidth: true
        QQC.Label { text: qsTr("Ring size") }
        QQC.Slider {
            Layout.fillWidth: true
            from: 0.08
            to: 0.30
            value: page.cfg_RingScale
            onMoved: page.cfg_RingScale = value
        }
    }
    QQC.Label {
        text: qsTr("The lock screen shows the last saved reading from this computer. It does not sign in or fetch usage itself.")
        wrapMode: Text.WordWrap
        Layout.fillWidth: true
    }
}

// SPDX-License-Identifier: MIT
import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Window
import org.kde.plasma.plasmoid
import org.kde.plasma.core as PlasmaCore
import org.kde.plasma.plasma5support as Plasma5Support

PlasmoidItem {
    id: root
    Plasmoid.backgroundHints: PlasmaCore.Types.NoBackground
    signal editRequested()
    Plasmoid.contextualActions: [
        PlasmaCore.Action {
            text: i18n("Edit computer label…")
            icon.name: "document-edit"
            onTriggered: root.editRequested()
        }
    ]
    preferredRepresentation: fullRepresentation
    fullRepresentation: Item {
        Layout.minimumWidth: card.implicitWidth
        Layout.minimumHeight: card.implicitHeight
        Layout.preferredWidth: card.implicitWidth
        Layout.preferredHeight: card.implicitHeight

        Connections {
            target: root
            function onEditRequested() {
                editor.text = card.subtitle
                dialog.show()
                dialog.requestActivate()
                editor.forceActiveFocus()
            }
        }
        Plasma5Support.DataSource {
            id: hostReader
            engine: "executable"
            connectedSources: []
            onNewData: (source, data) => {
                disconnectSource(source)
                if (data["exit code"] === 0 && typeof data.stdout === "string")
                    card.setDetectedHostname(data.stdout)
            }
        }
        Component.onCompleted: hostReader.connectSource("/usr/bin/hostname")
        Timer {
            interval: 60000
            repeat: true
            running: true
            onTriggered: hostReader.connectSource("/usr/bin/hostname")
        }
        ComputerLabel {
            id: card
            scaleFactor: Math.max(0.25, Math.min(1.5, Screen.width / 3840, Screen.height / 2160))
            maxLabelWidth: Screen.width * 0.75
            anchors.right: parent.right
            anchors.bottom: parent.bottom
            width: implicitWidth
            height: implicitHeight
        }
        Window {
            id: dialog
            title: i18n("Wallaby Widget: Computer Label")
            modality: Qt.ApplicationModal
            width: 440
            height: 140
            ColumnLayout {
                anchors.fill: parent
                anchors.margins: 18
                Label { text: i18n("Gold second line (blank to hide):") }
                TextField {
                    id: editor
                    Layout.fillWidth: true
                    maximumLength: 160
                    onAccepted: { card.saveSubtitle(text); dialog.close() }
                }
                DialogButtonBox {
                    Layout.fillWidth: true
                    standardButtons: DialogButtonBox.Ok | DialogButtonBox.Cancel
                    onAccepted: { card.saveSubtitle(editor.text); dialog.close() }
                    onRejected: dialog.close()
                }
            }
        }
    }
}

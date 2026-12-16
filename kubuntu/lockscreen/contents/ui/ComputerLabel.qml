// SPDX-License-Identifier: MIT
import QtQuick
import QtCore

Rectangle {
    id: label
    property real scaleFactor: 1
    property real maxLabelWidth: 900 * scaleFactor
    property alias subtitle: shared.subtitle
    readonly property bool hasHostname: shared.hostname.trim().length > 0

    Settings {
        id: shared
        location: String(StandardPaths.writableLocation(StandardPaths.GenericConfigLocation)).replace(/\/$/, "") + "/wallaby-widget-label.ini"
        property string hostname: ""
        property string subtitle: ""
    }
    function setDetectedHostname(value) {
        const detected = value.trim()
        if (!/^[A-Za-z0-9][A-Za-z0-9.-]*$/.test(detected)) return
        shared.hostname = detected.includes(".") ? detected : detected + ".local"
        shared.sync()
    }
    function saveSubtitle(value) {
        if (value === undefined) return
        shared.subtitle = value.trim().slice(0, 160)
        shared.sync()
    }
    TextMetrics { id: topInk; text: top.text; font: top.font }
    TextMetrics { id: bottomInk; text: bottom.text; font: bottom.font }
    readonly property real inkWidth: Math.max(topInk.tightBoundingRect.width, bottomInk.tightBoundingRect.width)
    readonly property real horizontalPadding: 73 * scaleFactor
    readonly property bool clipped: inkWidth + 2 * horizontalPadding > maxLabelWidth
    implicitWidth: Math.min(maxLabelWidth, Math.ceil(inkWidth + 2 * horizontalPadding))
    implicitHeight: Math.ceil(Math.max((shared.subtitle ? 296 : 155) * scaleFactor, lines.implicitHeight + 64 * scaleFactor))
    radius: 24 * scaleFactor
    color: "#ae121925"
    border.color: "#d7ad68"
    border.width: Math.max(1, 3 * scaleFactor)

    Column {
        id: lines
        anchors.verticalCenter: parent.verticalCenter
        x: label.horizontalPadding
        width: Math.max(0, parent.width - 2*x)
        spacing: 9 * label.scaleFactor
        Text {
            id: top
            x: label.clipped ? 0 : -topInk.tightBoundingRect.x
            width: label.clipped ? parent.width : Math.max(parent.width, implicitWidth)
            text: shared.hostname
            textFormat: Text.PlainText
            elide: Text.ElideRight
            color: "#fff3dc"
            font.pixelSize: Math.max(12, Math.round(80 * label.scaleFactor))
            font.weight: Font.DemiBold
        }
        Text {
            id: bottom
            x: label.clipped ? 0 : -bottomInk.tightBoundingRect.x
            width: label.clipped ? parent.width : Math.max(parent.width, implicitWidth)
            visible: text.length > 0
            text: shared.subtitle
            textFormat: Text.PlainText
            elide: Text.ElideRight
            color: "#e0b974"
            font.pixelSize: Math.max(10, Math.round(49 * label.scaleFactor))
        }
    }
}

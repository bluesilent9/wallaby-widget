// SPDX-License-Identifier: MIT
import QtQuick
import org.kde.plasma.wallpapers.image as KDEImage

Item {
    id: root
    property string imageSetting: ""
    Rectangle { anchors.fill: parent; color: "#101722" }
    KDEImage.MediaProxy {
        id: mediaProxy
        source: {
            const value = root.imageSetting.trim()
            // The screen-lock wallpaper accepts only local files or installed theme names.
            return (/^([a-z][a-z0-9+.-]*):/i.test(value) && !value.startsWith("file:")) ? "" : value
        }
        targetSize: Qt.size(Math.max(1, root.width * Screen.devicePixelRatio),
                            Math.max(1, root.height * Screen.devicePixelRatio))
    }
    Image {
        anchors.fill: parent
        source: mediaProxy.modelImage
        fillMode: Image.PreserveAspectCrop
        asynchronous: true
        cache: true
        sourceSize: Qt.size(Math.max(1, root.width * Screen.devicePixelRatio),
                            Math.max(1, root.height * Screen.devicePixelRatio))
    }
}

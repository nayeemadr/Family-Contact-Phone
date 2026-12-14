package androidx.compose.material.icons.automirrored.rounded

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _backspace: ImageVector? = null

val Icons.AutoMirrored.Rounded.Backspace: ImageVector
  get() {
    _backspace?.let { return it }
    _backspace = materialIcon(name = "AutoMirrored.Rounded.Backspace", autoMirror = true) {
      materialPath {
        moveTo(22.0f, 3.0f)
        lineTo(7.0f, 3.0f)
        curveToRelative(-0.69f, 0.0f, -1.23f, 0.35f, -1.59f, 0.88f)
        lineTo(0.37f, 11.45f)
        curveToRelative(-0.22f, 0.34f, -0.22f, 0.77f, 0.0f, 1.11f)
        lineToRelative(5.04f, 7.56f)
        curveToRelative(0.36f, 0.52f, 0.9f, 0.88f, 1.59f, 0.88f)
        horizontalLineToRelative(15.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(24.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.3f, 16.3f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        lineTo(14.0f, 13.41f)
        lineToRelative(-2.89f, 2.89f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        lineTo(12.59f, 12.0f)
        lineTo(9.7f, 9.11f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineTo(14.0f, 10.59f)
        lineToRelative(2.89f, -2.89f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineTo(15.41f, 12.0f)
        lineToRelative(2.89f, 2.89f)
        curveToRelative(0.38f, 0.38f, 0.38f, 1.02f, 0.0f, 1.41f)
        close()
      }
    }
    return _backspace!!
  }

private var _callMade: ImageVector? = null

val Icons.AutoMirrored.Rounded.CallMade: ImageVector
  get() {
    _callMade?.let { return it }
    _callMade = materialIcon(name = "AutoMirrored.Rounded.CallMade", autoMirror = true) {
      materialPath {
        moveTo(9.0f, 6.0f)
        curveToRelative(0.0f, 0.56f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(5.59f)
        lineTo(4.7f, 17.89f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineTo(17.0f, 8.41f)
        verticalLineTo(14.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    return _callMade!!
  }

private var _callMissed: ImageVector? = null

val Icons.AutoMirrored.Rounded.CallMissed: ImageVector
  get() {
    _callMissed?.let { return it }
    _callMissed = materialIcon(name = "AutoMirrored.Rounded.CallMissed", autoMirror = true) {
      materialPath {
        moveTo(18.89f, 7.7f)
        lineTo(12.0f, 14.59f)
        lineTo(6.41f, 9.0f)
        horizontalLineTo(10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.59f)
        lineToRelative(6.29f, 6.29f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(7.59f, -7.59f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(-0.38f, -0.38f, -1.02f, -0.38f, -1.4f, 0.0f)
        close()
      }
    }
    return _callMissed!!
  }

private var _callReceived: ImageVector? = null

val Icons.AutoMirrored.Rounded.CallReceived: ImageVector
  get() {
    _callReceived?.let { return it }
    _callReceived = materialIcon(name = "AutoMirrored.Rounded.CallReceived", autoMirror = true) {
      materialPath {
        moveTo(19.3f, 4.71f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineTo(7.0f, 15.59f)
        verticalLineTo(10.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(8.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(8.41f)
        lineTo(19.3f, 6.11f)
        curveToRelative(0.38f, -0.38f, 0.38f, -1.02f, 0.0f, -1.4f)
        close()
      }
    }
    return _callReceived!!
  }

private var _logout: ImageVector? = null

val Icons.AutoMirrored.Rounded.Logout: ImageVector
  get() {
    _logout?.let { return it }
    _logout = materialIcon(name = "AutoMirrored.Rounded.Logout", autoMirror = true) {
      materialPath {
        moveTo(5.0f, 5.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(5.0f)
        curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(5.0f)
        close()
      }
      materialPath {
        moveTo(20.65f, 11.65f)
        lineToRelative(-2.79f, -2.79f)
        curveTo(17.54f, 8.54f, 17.0f, 8.76f, 17.0f, 9.21f)
        verticalLineTo(11.0f)
        horizontalLineToRelative(-7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(7.0f)
        verticalLineToRelative(1.79f)
        curveToRelative(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f)
        lineToRelative(2.79f, -2.79f)
        curveTo(20.84f, 12.16f, 20.84f, 11.84f, 20.65f, 11.65f)
        close()
      }
    }
    return _logout!!
  }

private var _volumeUp: ImageVector? = null

val Icons.AutoMirrored.Rounded.VolumeUp: ImageVector
  get() {
    _volumeUp?.let { return it }
    _volumeUp = materialIcon(name = "AutoMirrored.Rounded.VolumeUp", autoMirror = true) {
      materialPath {
        moveTo(3.0f, 10.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        lineToRelative(3.29f, 3.29f)
        curveToRelative(0.63f, 0.63f, 1.71f, 0.18f, 1.71f, -0.71f)
        lineTo(12.0f, 6.41f)
        curveToRelative(0.0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f)
        lineTo(7.0f, 9.0f)
        lineTo(4.0f, 9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(16.5f, 12.0f)
        curveToRelative(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
        verticalLineToRelative(8.05f)
        curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f)
        close()
        moveTo(14.0f, 4.45f)
        verticalLineToRelative(0.2f)
        curveToRelative(0.0f, 0.38f, 0.25f, 0.71f, 0.6f, 0.85f)
        curveTo(17.18f, 6.53f, 19.0f, 9.06f, 19.0f, 12.0f)
        reflectiveCurveToRelative(-1.82f, 5.47f, -4.4f, 6.5f)
        curveToRelative(-0.36f, 0.14f, -0.6f, 0.47f, -0.6f, 0.85f)
        verticalLineToRelative(0.2f)
        curveToRelative(0.0f, 0.63f, 0.63f, 1.07f, 1.21f, 0.85f)
        curveTo(18.6f, 19.11f, 21.0f, 15.84f, 21.0f, 12.0f)
        reflectiveCurveToRelative(-2.4f, -7.11f, -5.79f, -8.4f)
        curveToRelative(-0.58f, -0.23f, -1.21f, 0.22f, -1.21f, 0.85f)
        close()
      }
    }
    return _volumeUp!!
  }


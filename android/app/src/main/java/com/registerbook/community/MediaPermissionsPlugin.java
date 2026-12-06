package com.registerbook.community;

import android.Manifest;

import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Requests Android call permissions only after the user starts or answers a call. */
@CapacitorPlugin(
    name = "MediaPermissions",
    permissions = {
        @Permission(alias = "microphone", strings = { Manifest.permission.RECORD_AUDIO }),
        @Permission(alias = "camera", strings = { Manifest.permission.CAMERA })
    }
)
public class MediaPermissionsPlugin extends Plugin {

    @PluginMethod
    public void requestForCall(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) {
            requestPermissionForAlias("microphone", call, "microphonePermissionResult");
            return;
        }
        requestCameraIfNeeded(call);
    }

    @PermissionCallback
    private void microphonePermissionResult(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) {
            resolveCallPermissionState(call);
            return;
        }
        requestCameraIfNeeded(call);
    }

    private void requestCameraIfNeeded(PluginCall call) {
        boolean video = call.getBoolean("video", false);
        if (video && getPermissionState("camera") != PermissionState.GRANTED) {
            requestPermissionForAlias("camera", call, "cameraPermissionResult");
            return;
        }
        resolveCallPermissionState(call);
    }

    @PermissionCallback
    private void cameraPermissionResult(PluginCall call) {
        resolveCallPermissionState(call);
    }

    private void resolveCallPermissionState(PluginCall call) {
        boolean microphone = getPermissionState("microphone") == PermissionState.GRANTED;
        boolean camera = getPermissionState("camera") == PermissionState.GRANTED;
        boolean video = call.getBoolean("video", false);
        JSObject result = new JSObject();
        result.put("microphone", microphone);
        result.put("camera", camera);
        result.put("granted", microphone && (!video || camera));
        result.put("video", video);
        call.resolve(result);
    }
}

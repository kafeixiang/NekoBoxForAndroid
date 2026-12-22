package io.nekohasekai.sagernet.fmt.http;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.KryoConverters;
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean;

public class HttpBean extends StandardV2RayBean {

    public String username;
    public String password;
    public Integer httpVersion;
    public Boolean disableVersionFallback;
    public String connectionRotationInterval;

    @Override
    public void initializeDefaultValues() {
        super.initializeDefaultValues();
        if (username == null) username = "";
        if (password == null) password = "";
        if (httpVersion == null || httpVersion < 0 || httpVersion > 3) httpVersion = 0;
        if (disableVersionFallback == null) disableVersionFallback = false;
        if (connectionRotationInterval == null) connectionRotationInterval = "";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(1);
        super.serialize(output);
        output.writeString(username);
        output.writeString(password);
        // v1
        output.writeInt(httpVersion != null ? httpVersion : 0);
        output.writeBoolean(disableVersionFallback != null ? disableVersionFallback : false);
        output.writeString(connectionRotationInterval == null ? "" : connectionRotationInterval);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        username = input.readString();
        password = input.readString();
        if (version >= 1) {
            httpVersion = input.readInt();
            disableVersionFallback = input.readBoolean();
            connectionRotationInterval = input.readString();
        } else {
            httpVersion = 0;
            disableVersionFallback = false;
            connectionRotationInterval = "";
        }
    }

    @NotNull
    @Override
    public HttpBean clone() {
        return KryoConverters.deserialize(new HttpBean(), KryoConverters.serialize(this));
    }

    public static final Creator<HttpBean> CREATOR = new CREATOR<HttpBean>() {
        @NonNull
        @Override
        public HttpBean newInstance() {
            return new HttpBean();
        }

        @Override
        public HttpBean[] newArray(int size) {
            return new HttpBean[size];
        }
    };
}
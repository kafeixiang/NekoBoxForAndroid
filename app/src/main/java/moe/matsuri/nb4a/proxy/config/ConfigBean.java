package moe.matsuri.nb4a.proxy.config;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;
import com.google.gson.JsonObject;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.KryoConverters;
import io.nekohasekai.sagernet.fmt.internal.InternalBean;
import moe.matsuri.nb4a.utils.JavaUtil;

public class ConfigBean extends InternalBean {

    public Integer type; // 0=config 1=outbound
    public String config;

    private transient String lastParsedConfig;

    @Override
    public void initializeDefaultValues() {
        super.initializeDefaultValues();
        if (type == null) type = 0;
        if (config == null) config = "";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeInt(type);
        output.writeString(config);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        type = input.readInt();
        config = input.readString();
    }

    @Override
    public String displayName() {
        if (JavaUtil.isNotBlank(name)) {
            return name;
        } else {
            return "Custom " + Math.abs(hashCode());
        }
    }

    public String displayType() {
        if (type != null && type == 1 && JavaUtil.isNotBlank(config)) {
            try {
                JsonObject json = JavaUtil.gson.fromJson(config, JsonObject.class);
                if (json != null && json.has("type")) {
                    return json.get("type").getAsString() + " (sing-box)";
                }
            } catch (Exception ignored) {
            }
        }
        return type != null && type == 0 ? "sing-box config" : "sing-box outbound";
    }

    public void parseAddressFromConfig() {
        if (JavaUtil.isNotBlank(config)) {
            try {
                JsonObject json = JavaUtil.gson.fromJson(config, JsonObject.class);
                if (json != null) {
                    if (json.has("server")) {
                        serverAddress = json.get("server").getAsString();
                    } else if (json.has("remote_addr")) {
                        serverAddress = json.get("remote_addr").getAsString();
                    }
                    if (json.has("server_port")) {
                        serverPort = json.get("server_port").getAsInt();
                    } else if (json.has("port")) {
                        serverPort = json.get("port").getAsInt();
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void ensureAddressParsed() {
        if ((JavaUtil.isNullOrBlank(serverAddress) || "127.0.0.1".equals(serverAddress))
                && !java.util.Objects.equals(lastParsedConfig, config)) {
            parseAddressFromConfig();
            lastParsedConfig = config;
        }
    }

    @NotNull
    @Override
    public String displayAddress() {
        ensureAddressParsed();
        if (JavaUtil.isNotBlank(serverAddress) && !"127.0.0.1".equals(serverAddress)) {
            return io.nekohasekai.sagernet.ktx.NetsKt.wrapIPV6Host(serverAddress) + ":" + (serverPort != null ? serverPort : "");
        }
        return "";
    }

    @Override
    public boolean canICMPing() {
        ensureAddressParsed();
        return JavaUtil.isNotBlank(serverAddress) && !"127.0.0.1".equals(serverAddress);
    }

    @Override
    public boolean canTCPing() {
        ensureAddressParsed();
        return JavaUtil.isNotBlank(serverAddress) && !"127.0.0.1".equals(serverAddress) && serverPort != null && serverPort > 0;
    }

    @NotNull
    @Override
    public ConfigBean clone() {
        return KryoConverters.deserialize(new ConfigBean(), KryoConverters.serialize(this));
    }

    public static final Creator<ConfigBean> CREATOR = new CREATOR<ConfigBean>() {
        @NonNull
        @Override
        public ConfigBean newInstance() {
            return new ConfigBean();
        }

        @Override
        public ConfigBean[] newArray(int size) {
            return new ConfigBean[size];
        }
    };
}
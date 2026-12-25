package io.nekohasekai.sagernet.fmt.netbird;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;

public class NetBirdBean extends AbstractBean {

    public String stateDirectory;
    public String managementURL;
    public String setupKey;
    public String hostname;
    public String extraDNSLabels;
    public String preSharedKey;
    public String postQuantum;
    public Integer listenPort;
    public String exitNode;
    public Integer mtu;
    public Boolean systemInterface;
    public String udpTimeout;
    public Boolean acceptDefaultResolvers;
    public Boolean acceptSearchDomain;

    @Override
    public void initializeDefaultValues() {
        super.initializeDefaultValues();
        if (stateDirectory == null) stateDirectory = "";
        if (managementURL == null) managementURL = "";
        if (setupKey == null) setupKey = "";
        if (hostname == null) hostname = "";
        if (extraDNSLabels == null) extraDNSLabels = "";
        if (preSharedKey == null) preSharedKey = "";
        if (postQuantum == null) postQuantum = "";
        if (listenPort == null) listenPort = 0;
        if (exitNode == null) exitNode = "";
        if (mtu == null) mtu = 0;
        if (systemInterface == null) systemInterface = false;
        if (udpTimeout == null) udpTimeout = "";
        if (acceptDefaultResolvers == null) acceptDefaultResolvers = false;
        if (acceptSearchDomain == null) acceptSearchDomain = false;
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeString(stateDirectory != null ? stateDirectory : "");
        output.writeString(managementURL != null ? managementURL : "");
        output.writeString(setupKey != null ? setupKey : "");
        output.writeString(hostname != null ? hostname : "");
        output.writeString(extraDNSLabels != null ? extraDNSLabels : "");
        output.writeString(preSharedKey != null ? preSharedKey : "");
        output.writeString(postQuantum != null ? postQuantum : "");
        output.writeInt(listenPort != null ? listenPort : 0);
        output.writeString(exitNode != null ? exitNode : "");
        output.writeInt(mtu != null ? mtu : 0);
        output.writeBoolean(systemInterface != null ? systemInterface : false);
        output.writeString(udpTimeout != null ? udpTimeout : "");
        output.writeBoolean(acceptDefaultResolvers != null ? acceptDefaultResolvers : false);
        output.writeBoolean(acceptSearchDomain != null ? acceptSearchDomain : false);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        stateDirectory = input.readString();
        managementURL = input.readString();
        setupKey = input.readString();
        hostname = input.readString();
        extraDNSLabels = input.readString();
        preSharedKey = input.readString();
        postQuantum = input.readString();
        listenPort = input.readInt();
        exitNode = input.readString();
        mtu = input.readInt();
        systemInterface = input.readBoolean();
        udpTimeout = input.readString();
        acceptDefaultResolvers = input.readBoolean();
        acceptSearchDomain = input.readBoolean();
    }

    @NotNull
    @Override
    public String displayName() {
        if (name != null && !name.isEmpty()) return name;
        if (hostname != null && !hostname.isEmpty()) return hostname;
        return "NetBird";
    }

    @NotNull
    @Override
    public String displayAddress() {
        if (managementURL != null && !managementURL.isEmpty()) return managementURL;
        if (exitNode != null && !exitNode.isEmpty()) return exitNode;
        return "";
    }

    @Override
    public boolean canICMPing() {
        return false;
    }

    @Override
    public boolean canTCPing() {
        return false;
    }

    @Override
    public boolean canMapping() {
        return false;
    }

    @NotNull
    @Override
    public NetBirdBean clone() {
        return KryoConverters.deserialize(new NetBirdBean(), KryoConverters.serialize(this));
    }

    public static final Creator<NetBirdBean> CREATOR = new CREATOR<NetBirdBean>() {
        @NonNull
        @Override
        public NetBirdBean newInstance() {
            return new NetBirdBean();
        }

        @Override
        public NetBirdBean[] newArray(int size) {
            return new NetBirdBean[size];
        }
    };
}

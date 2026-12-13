package io.nekohasekai.sagernet.fmt.ikev2;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;

public class IKEv2Bean extends AbstractBean {

    public static final int AUTH_PSK = 0;
    public static final int AUTH_PASSWORD = 1;
    public static final int AUTH_CERT = 2;
    public static final int AUTH_EAP_TLS = 3;

    public static final int DEFAULT_PORT = 500;
    public static final int DEFAULT_NAT_TRAVERSAL_PORT = 4500;

    public static final String TRANSPORT_AUTO = "";
    public static final String TRANSPORT_UDP = "udp";
    public static final String TRANSPORT_UDP_ENCAPSULATION = "udp_encapsulation";
    public static final String TRANSPORT_TCP = "tcp";

    public static final String POST_QUANTUM_OFF = "";
    public static final String POST_QUANTUM_PREFERRED = "preferred";
    public static final String POST_QUANTUM_REQUIRED = "required";

    public String localId;
    public String remoteId;
    public Integer authType;
    public String preSharedKey;
    public String username;
    public String password;
    public String certificate;
    public String clientCertificate;
    public String clientKey;
    public String eapTlsIdentity;
    public String eapTlsServerName;
    public String eapTlsCertificate;
    public String eapTlsClientCertificate;
    public String eapTlsClientKey;
    public String transport;
    public Integer natTraversalPort;
    public Boolean tcpFallback;
    public Integer tcpFallbackPort;
    public Integer mtu;
    public String postQuantum;

    @Override
    public void initializeDefaultValues() {
        if (serverPort == null || serverPort <= 0) {
            serverPort = DEFAULT_PORT;
        }
        super.initializeDefaultValues();
        if (localId == null) localId = "";
        if (remoteId == null) remoteId = "";
        if (authType == null || authType < AUTH_PSK || authType > AUTH_EAP_TLS) {
            authType = AUTH_PSK;
        }
        if (preSharedKey == null) preSharedKey = "";
        if (username == null) username = "";
        if (password == null) password = "";
        if (certificate == null) certificate = "";
        if (clientCertificate == null) clientCertificate = "";
        if (clientKey == null) clientKey = "";
        if (eapTlsIdentity == null) eapTlsIdentity = "";
        if (eapTlsServerName == null) eapTlsServerName = "";
        if (eapTlsCertificate == null) eapTlsCertificate = "";
        if (eapTlsClientCertificate == null) eapTlsClientCertificate = "";
        if (eapTlsClientKey == null) eapTlsClientKey = "";
        if (transport == null) transport = TRANSPORT_AUTO;
        if (natTraversalPort == null) natTraversalPort = 0;
        if (tcpFallback == null) tcpFallback = false;
        if (tcpFallbackPort == null) tcpFallbackPort = 0;
        if (mtu == null) mtu = 0;
        if (postQuantum == null) postQuantum = POST_QUANTUM_OFF;
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeString(localId);
        output.writeString(remoteId);
        output.writeInt(authType != null ? authType : AUTH_PSK);
        output.writeString(preSharedKey);
        output.writeString(username);
        output.writeString(password);
        output.writeString(certificate);
        output.writeString(clientCertificate);
        output.writeString(clientKey);
        output.writeString(eapTlsIdentity);
        output.writeString(eapTlsServerName);
        output.writeString(eapTlsCertificate);
        output.writeString(eapTlsClientCertificate);
        output.writeString(eapTlsClientKey);
        output.writeString(transport);
        output.writeInt(natTraversalPort != null ? natTraversalPort : 0);
        output.writeBoolean(tcpFallback != null ? tcpFallback : false);
        output.writeInt(tcpFallbackPort != null ? tcpFallbackPort : 0);
        output.writeInt(mtu != null ? mtu : 0);
        output.writeString(postQuantum);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        localId = input.readString();
        remoteId = input.readString();
        authType = input.readInt();
        preSharedKey = input.readString();
        username = input.readString();
        password = input.readString();
        certificate = input.readString();
        clientCertificate = input.readString();
        clientKey = input.readString();
        eapTlsIdentity = input.readString();
        eapTlsServerName = input.readString();
        eapTlsCertificate = input.readString();
        eapTlsClientCertificate = input.readString();
        eapTlsClientKey = input.readString();
        transport = input.readString();
        natTraversalPort = input.readInt();
        tcpFallback = input.readBoolean();
        tcpFallbackPort = input.readInt();
        mtu = input.readInt();
        postQuantum = input.readString();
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
    public IKEv2Bean clone() {
        return KryoConverters.deserialize(new IKEv2Bean(), KryoConverters.serialize(this));
    }

    public static final Creator<IKEv2Bean> CREATOR = new CREATOR<IKEv2Bean>() {
        @NonNull
        @Override
        public IKEv2Bean newInstance() {
            return new IKEv2Bean();
        }

        @Override
        public IKEv2Bean[] newArray(int size) {
            return new IKEv2Bean[size];
        }
    };
}

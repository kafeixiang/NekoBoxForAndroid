package io.nekohasekai.sagernet.fmt.sstp;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;

public class SSTPBean extends AbstractBean {

    public static final int DEFAULT_PORT = 443;

    public static final String AUTH_MSCHAPV2 = "mschapv2";
    public static final String AUTH_EAP_MSCHAPV2 = "eap-mschapv2";
    public static final String AUTH_PEAP = "peap";
    public static final String AUTH_MSCHAP = "mschap";
    public static final String AUTH_CHAP = "chap";
    public static final String AUTH_PAP = "pap";
    public static final String AUTH_EAP_TLS = "eap-tls";
    public static final String AUTH_EAP_MD5 = "eap-md5";

    public static final List<String> AUTH_METHODS = Collections.unmodifiableList(Arrays.asList(
            AUTH_MSCHAPV2,
            AUTH_EAP_MSCHAPV2,
            AUTH_PEAP,
            AUTH_MSCHAP,
            AUTH_CHAP,
            AUTH_PAP,
            AUTH_EAP_TLS,
            AUTH_EAP_MD5
    ));

    public static final Set<String> EAP_METHODS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            AUTH_EAP_MSCHAPV2,
            AUTH_PEAP,
            AUTH_EAP_TLS,
            AUTH_EAP_MD5
    )));

    public static final Set<String> EAP_TLS_METHODS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            AUTH_PEAP,
            AUTH_EAP_TLS
    )));

    public String host;
    public Integer mtu;

    // Auth
    public String authMethods;
    public String username;
    public String password;
    public String identity;
    public Boolean mppe;

    // EAP-TLS
    public String eapTlsServerName;
    public Boolean eapTlsInsecure;
    public String eapTlsCertificate;
    public String eapTlsClientCertificate;
    public String eapTlsClientKey;

    // Transport TLS
    public String serverName;
    public String alpn;
    public String certificates;
    public String certificateSha256;
    public String certPublicKeySha256;
    public String utlsFingerprint;
    public Boolean allowInsecure;
    public Boolean disableSNI;
    public String tlsFragment;
    public String tlsFragmentFallbackDelay;
    public String tlsSpoof;
    public String tlsSpoofMethod;
    public Boolean ech;
    public String echConfig;
    public String echQueryServerName;
    public String clientCert;
    public String clientKey;

    public List<String> parsedAuthMethods() {
        if (authMethods == null || authMethods.trim().isEmpty()) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String token : authMethods.split("[,\\n\\r\\s]+")) {
            String trimmed = token.trim().toLowerCase();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return new ArrayList<>(out);
    }

    public static boolean needsCredentials(List<String> methods) {
        if (methods == null || methods.isEmpty()) return true;
        for (String m : methods) {
            if (!AUTH_EAP_TLS.equals(m)) return true;
        }
        return false;
    }

    public static boolean needsEapIdentity(List<String> methods) {
        if (methods == null || methods.isEmpty()) return true;
        for (String m : methods) {
            if (EAP_METHODS.contains(m)) return true;
        }
        return false;
    }

    public static boolean usesEapTls(List<String> methods) {
        if (methods == null || methods.isEmpty()) return false;
        for (String m : methods) {
            if (EAP_TLS_METHODS.contains(m)) return true;
        }
        return false;
    }

    public boolean hasEapTlsFields() {
        return (eapTlsServerName != null && !eapTlsServerName.trim().isEmpty())
                || Boolean.TRUE.equals(eapTlsInsecure)
                || (eapTlsCertificate != null && !eapTlsCertificate.trim().isEmpty())
                || (eapTlsClientCertificate != null && !eapTlsClientCertificate.trim().isEmpty())
                || (eapTlsClientKey != null && !eapTlsClientKey.trim().isEmpty());
    }

    public boolean shouldShowEapTls() {
        return usesEapTls(parsedAuthMethods()) || hasEapTlsFields();
    }

    @Override
    public void initializeDefaultValues() {
        if (serverPort == null || serverPort <= 0) {
            serverPort = DEFAULT_PORT;
        }
        super.initializeDefaultValues();
        if (host == null) host = "";
        if (mtu == null) mtu = 0;
        if (authMethods == null) authMethods = "";
        if (username == null) username = "";
        if (password == null) password = "";
        if (identity == null) identity = "";
        if (mppe == null) mppe = false;

        if (eapTlsServerName == null) eapTlsServerName = "";
        if (eapTlsInsecure == null) eapTlsInsecure = false;
        if (eapTlsCertificate == null) eapTlsCertificate = "";
        if (eapTlsClientCertificate == null) eapTlsClientCertificate = "";
        if (eapTlsClientKey == null) eapTlsClientKey = "";

        if (serverName == null) serverName = "";
        if (alpn == null) alpn = "";
        if (certificates == null) certificates = "";
        if (certificateSha256 == null) certificateSha256 = "";
        if (certPublicKeySha256 == null) certPublicKeySha256 = "";
        if (utlsFingerprint == null) utlsFingerprint = "";
        if (allowInsecure == null) allowInsecure = false;
        if (disableSNI == null) disableSNI = false;
        if (tlsFragment == null) tlsFragment = "";
        if (tlsFragmentFallbackDelay == null || tlsFragmentFallbackDelay.isEmpty()) {
            tlsFragmentFallbackDelay = "500ms";
        }
        if (tlsSpoof == null) tlsSpoof = "";
        if (tlsSpoofMethod == null || tlsSpoofMethod.isEmpty()) tlsSpoofMethod = "wrong-sequence";
        if (ech == null) ech = false;
        if (echConfig == null) echConfig = "";
        if (echQueryServerName == null) echQueryServerName = "";
        if (clientCert == null) clientCert = "";
        if (clientKey == null) clientKey = "";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeString(host);
        output.writeInt(mtu != null ? mtu : 0);
        output.writeString(authMethods);
        output.writeString(username);
        output.writeString(password);
        output.writeString(identity);
        output.writeBoolean(mppe != null ? mppe : false);

        output.writeString(eapTlsServerName);
        output.writeBoolean(eapTlsInsecure != null ? eapTlsInsecure : false);
        output.writeString(eapTlsCertificate);
        output.writeString(eapTlsClientCertificate);
        output.writeString(eapTlsClientKey);

        output.writeString(serverName);
        output.writeString(alpn);
        output.writeString(certificates);
        output.writeString(certificateSha256);
        output.writeString(certPublicKeySha256);
        output.writeString(utlsFingerprint);
        output.writeBoolean(allowInsecure != null ? allowInsecure : false);
        output.writeBoolean(disableSNI != null ? disableSNI : false);
        output.writeString(tlsFragment);
        output.writeString(tlsFragmentFallbackDelay);
        output.writeString(tlsSpoof);
        output.writeString(tlsSpoofMethod);
        output.writeBoolean(ech != null ? ech : false);
        output.writeString(echConfig);
        output.writeString(echQueryServerName);
        output.writeString(clientCert);
        output.writeString(clientKey);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        host = input.readString();
        mtu = input.readInt();
        authMethods = input.readString();
        username = input.readString();
        password = input.readString();
        identity = input.readString();
        mppe = input.readBoolean();

        eapTlsServerName = input.readString();
        eapTlsInsecure = input.readBoolean();
        eapTlsCertificate = input.readString();
        eapTlsClientCertificate = input.readString();
        eapTlsClientKey = input.readString();

        serverName = input.readString();
        alpn = input.readString();
        certificates = input.readString();
        certificateSha256 = input.readString();
        certPublicKeySha256 = input.readString();
        utlsFingerprint = input.readString();
        allowInsecure = input.readBoolean();
        disableSNI = input.readBoolean();
        tlsFragment = input.readString();
        tlsFragmentFallbackDelay = input.readString();
        tlsSpoof = input.readString();
        tlsSpoofMethod = input.readString();
        ech = input.readBoolean();
        echConfig = input.readString();
        echQueryServerName = input.readString();
        clientCert = input.readString();
        clientKey = input.readString();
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
    public SSTPBean clone() {
        return KryoConverters.deserialize(new SSTPBean(), KryoConverters.serialize(this));
    }

    public static final Creator<SSTPBean> CREATOR = new CREATOR<SSTPBean>() {
        @NonNull
        @Override
        public SSTPBean newInstance() {
            return new SSTPBean();
        }

        @Override
        public SSTPBean[] newArray(int size) {
            return new SSTPBean[size];
        }
    };
}

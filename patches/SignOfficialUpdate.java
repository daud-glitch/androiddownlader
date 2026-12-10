import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Base64;

class SignOfficialUpdate {
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("keystore manifest signature");
        char[] store = System.getenv("STORE_PASS").toCharArray();
        char[] pass = System.getenv("KEY_PASS").toCharArray();
        String alias = System.getenv("KEY_ALIAS");
        KeyStore ks = KeyStore.getInstance(new File(args[0]), store);
        PrivateKey key = (PrivateKey) ks.getKey(alias, pass);
        String algorithm = switch (key.getAlgorithm()) {
            case "RSA" -> "SHA256withRSA";
            case "EC" -> "SHA256withECDSA";
            default -> throw new IllegalArgumentException("Unsupported signing key");
        };
        byte[] data = Files.readAllBytes(Path.of(args[1]));
        Signature sig = Signature.getInstance(algorithm);
        sig.initSign(key);
        sig.update(data);
        byte[] signed = sig.sign();
        sig.initVerify(ks.getCertificate(alias));
        sig.update(data);
        if (!sig.verify(signed)) throw new SecurityException("Manifest signature mismatch");
        Files.writeString(Path.of(args[2]), Base64.getEncoder().encodeToString(signed) + "\n");
    }
}

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HashSet;
import java.util.jar.JarFile;

/** Read each entry through JarFile, checking the actual signing certificate and digest. */
class VerifyUpload {
    public static void main(String[] args) throws Exception {
        try (var stream = Files.newInputStream(Path.of(args[1]));
             var archive = new JarFile(args[0], true)) {
            var cert = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(stream);
            cert.checkValidity();
            var entries = archive.entries();
            var files = new HashSet<String>();
            while (entries.hasMoreElements()) {
                var file = entries.nextElement();
                String name = file.getName();
                if (file.isDirectory() || name.startsWith("META-INF/")) continue;
                try (var in = archive.getInputStream(file)) { in.transferTo(OutputStream.nullOutputStream()); }
                var signers = file.getCertificates();
                if (!files.add(name) || signers == null || !cert.equals(signers[0])) {
                    throw new SecurityException("Unexpected signature or duplicate entry: " + name);
                }
            }
            if (!files.contains("base/manifest/AndroidManifest.xml")) throw new Exception("Missing manifest");
            System.out.println("Verified " + files.size() + " bundle entries with the upload certificate");
        }
    }
}

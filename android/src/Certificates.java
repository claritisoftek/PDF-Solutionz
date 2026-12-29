package app.pdfsolutionz.offline;

import com.artifex.mupdf.fitz.*;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.*;

/** Offline integrity verification. No claim about certificate trust or revocation. */
final class Certificates {
    private static final Provider BC=new BouncyCastleProvider();
    private static final class SigningKey extends PKCS7Signer {
        final PrivateKey key;
        final X509Certificate leaf;
        final java.security.cert.Certificate[] chain;
        SigningKey(InputStream input,char[] password)throws Exception{
            KeyStore store=KeyStore.getInstance("PKCS12",BC);
            store.load(input,password);
            String alias=null;
            for(String id:Collections.list(store.aliases()))if(store.isKeyEntry(id)){alias=id;break;}
            if(alias==null)throw new IOException("The signing ID has no private key.");
            key=(PrivateKey)store.getKey(alias,password);
            chain=store.getCertificateChain(alias);
            leaf=(X509Certificate)chain[0];leaf.checkValidity();
        }
        public PKCS7DistinguishedName name(){
            PKCS7DistinguishedName n=new PKCS7DistinguishedName();
            n.cn=leaf.getSubjectX500Principal().getName();return n;
        }
        public int maxDigest(){return 32768;}
        public byte[] sign(FitzInputStream input){
            try{
                String algorithm=key.getAlgorithm().equalsIgnoreCase("RSA")?"SHA256withRSA":"SHA256withECDSA";
                CMSSignedDataGenerator gen=new CMSSignedDataGenerator();
                gen.addCertificates(new JcaCertStore(Arrays.asList(chain)));
                gen.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().setProvider(BC).build()).build(
                    new JcaContentSignerBuilder(algorithm).setProvider(BC).build(key),leaf));
                return gen.generate(new CMSProcessableInput(input),false).getEncoded();
            }catch(Exception e){throw new IllegalArgumentException("This ID cannot sign the PDF.",e);}
        }
    }
    private static final class CMSProcessableInput implements CMSTypedData {
        final InputStream stream;
        CMSProcessableInput(InputStream in){stream=in;}
        public org.bouncycastle.asn1.ASN1ObjectIdentifier getContentType(){
            return org.bouncycastle.asn1.cms.CMSObjectIdentifiers.data;
        }
        public Object getContent(){return stream;}
        public void write(OutputStream out)throws IOException{
            // FitzInputStream uses the native fz_read convention of zero at EOF.
            byte[] chunk=new byte[32768];
            for(int n;(n=stream.read(chunk))>0;)out.write(chunk,0,n);
        }
    }
    static void sign(Engine.Source s,int n,InputStream id,char[] pass,File dest)throws Exception{
        PDFDocument d=Engine.open(s);
        try{
            if(!d.hasPermission(Document.PERMISSION_FORM)||d.countSignatures()!=0)
                throw new IOException("Use an unsigned document with form filling enabled.");
            SigningKey signer=new SigningKey(id,pass);
            PDFPage page=(PDFPage)d.loadPage(n);
            try{
                PDFWidget field=page.createSignature();
                try{
                    field.setRect(new Rect(0,0,0,0));
                    if(!field.sign(signer))throw new IOException("Signing failed.");
                    d.save(dest.getPath(),"compress");
                }finally{field.destroy();}
            }finally{page.destroy();signer.destroy();}
        }finally{d.destroy();Arrays.fill(pass,'\0');}
        if(!verify(new Engine.Source("Signed.pdf",dest)).startsWith("Intact"))
            throw new IOException("The new signature could not be verified.");
    }
    private static final class Checker extends PKCS7Verifier {
        String subject="Unknown signer";
        public int checkCertificate(byte[] cms){return PKCS7VerifierNotTrusted;}
        @SuppressWarnings("unchecked")
        public int checkDigest(FitzInputStream in,byte[] cms){
            try{
                org.bouncycastle.asn1.ASN1InputStream asn=new org.bouncycastle.asn1.ASN1InputStream(cms);
                CMSSignedData data=new CMSSignedData(new CMSProcessableInput(in),asn.readObject().getEncoded());
                Collection<SignerInformation> signers=data.getSignerInfos().getSigners();
                if(signers.size()!=1)return PKCS7VerifierDigestFailure;
                SignerInformation signer=signers.iterator().next();
                X509CertificateHolder cert=(X509CertificateHolder)data.getCertificates().getMatches(signer.getSID()).iterator().next();
                boolean ok=signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(cert));
                if(ok)subject=cert.getSubject().toString();
                return ok?PKCS7VerifierOK:PKCS7VerifierDigestFailure;
            }catch(Exception bad){return PKCS7VerifierDigestFailure;}
        }
    }
    static String verify(Engine.Source s)throws Exception{
        PDFDocument doc=Engine.open(s);
        StringBuilder report=new StringBuilder();
        try{
            for(int i=0;i<doc.countPages();i++){
                PDFPage page=(PDFPage)doc.loadPage(i);
                try{
                    PDFWidget[] fields=page.getWidgets();
                    if(fields==null)continue;
                    for(PDFWidget field:fields)try{
                        if(field.getFieldType()!=PDFWidget.TYPE_SIGNATURE||!field.isSigned())continue;
                        Checker checker=new Checker();
                        try{
                            boolean valid=field.checkDigest(checker)==PKCS7Verifier.PKCS7VerifierOK
                                &&!field.incrementalChangeSinceSigning();
                            report.append(valid?"Intact":"Invalid or modified").append(" · ").append(checker.subject).append("\n");
                        }finally{checker.destroy();}
                    }finally{field.destroy();}
                }finally{page.destroy();}
            }
        }finally{doc.destroy();}
        return report.length()==0?"No signed fields found.":report+"\nIntegrity only. Certificate trust and revocation were not checked.";
    }
}

package ru.mirea.fitness.service;
import com.google.zxing.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.Map;
@Service
public class QrService {
    public byte[] png(String value) {
        try {
            var matrix=new MultiFormatWriter().encode(value,BarcodeFormat.QR_CODE,420,420,
                Map.of(EncodeHintType.CHARACTER_SET,"UTF-8",EncodeHintType.MARGIN,4,EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.M));
            BufferedImage image=new BufferedImage(420,420,BufferedImage.TYPE_INT_RGB);
            for(int y=0;y<420;y++) for(int x=0;x<420;x++) image.setRGB(x,y,matrix.get(x,y)?0x000000:0xFFFFFF);
            ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);return out.toByteArray();
        } catch(WriterException | IOException e) { throw new IllegalStateException("Не удалось сформировать QR",e); }
    }
}

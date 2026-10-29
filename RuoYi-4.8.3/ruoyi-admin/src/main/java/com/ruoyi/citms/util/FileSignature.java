package com.ruoyi.citms.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.ruoyi.common.exception.ServiceException;

/**
 * 文件内容嗅探（P11-3，对应评审 P2-6）
 *
 * <p>背景：附件原先只校验扩展名（`xxx.jpg` 可以是任意内容），改名即可伪装。
 * 本类读文件头「魔数」判定真实类型族，要求与扩展名匹配。</p>
 *
 * <p><b>不看 {@code Content-Type} / {@code MultipartFile.getContentType()}</b>：
 * 那同样是客户端可控值，等于没校验。</p>
 *
 * <p>魔数表（写成常量便于评审核对）：</p>
 * <pre>
 *   JPEG  FFD8FF                     PNG  89504E47
 *   GIF   47494638                   BMP  424D
 *   PDF   25504446                   ZIP  504B0304（docx/xlsx/pptx 均为 zip 容器）
 *   OLE2  D0CF11E0A1B11AE1（doc/xls/ppt）
 *   RAR   52617221                   GZ   1F8B        BZ2 425A68
 *   MP4   偏移 4 处 "ftyp"            AVI  偏移 8 处 "AVI "
 *   RMVB  2E524D46                   TXT  无 NUL 字节且可按 UTF-8 解码
 * </pre>
 *
 * @author CITMS
 */
public final class FileSignature
{
    /** 读取的头部字节数（足够覆盖本表所有偏移：AVI 偏移 8 需 12 字节） */
    private static final int HEAD_LEN = 512;

    /** 扩展名 → 允许的魔数族集合 */
    private static final Map<String, Set<String>> ALLOW = new HashMap<String, Set<String>>();

    static
    {
        ALLOW.put("jpg", set("JPEG"));
        ALLOW.put("jpeg", set("JPEG"));
        ALLOW.put("png", set("PNG"));
        ALLOW.put("gif", set("GIF"));
        ALLOW.put("bmp", set("BMP"));
        ALLOW.put("pdf", set("PDF"));
        ALLOW.put("doc", set("OLE2"));
        ALLOW.put("xls", set("OLE2"));
        ALLOW.put("ppt", set("OLE2"));
        ALLOW.put("docx", set("ZIP"));
        ALLOW.put("xlsx", set("ZIP"));
        ALLOW.put("pptx", set("ZIP"));
        ALLOW.put("zip", set("ZIP"));
        ALLOW.put("rar", set("RAR"));
        ALLOW.put("gz", set("GZ"));
        ALLOW.put("bz2", set("BZ2"));
        ALLOW.put("mp4", set("MP4"));
        ALLOW.put("avi", set("AVI"));
        ALLOW.put("rmvb", set("RMVB"));
        ALLOW.put("txt", set("TEXT"));
    }

    private FileSignature()
    {
    }

    private static Set<String> set(String... v)
    {
        return new HashSet<String>(Arrays.asList(v));
    }

    /**
     * 校验「文件真实内容」与扩展名是否匹配，不匹配抛 {@link ServiceException}。
     *
     * @param ext  小写扩展名（不含点）
     * @param file 磁盘上的真实文件
     */
    public static void assertMatch(String ext, File file)
    {
        Set<String> allowed = ALLOW.get(ext == null ? "" : ext.toLowerCase());
        if (allowed == null)
        {
            // 白名单里没有的扩展名不该走到这里（上层已拦），兜底按拒绝处理
            throw new ServiceException("不支持的文件类型：" + ext);
        }
        String family = detect(file);
        if (!allowed.contains(family))
        {
            throw new ServiceException("文件内容与扩展名不符（扩展名 " + ext + "，实际内容 "
                    + family + "），已拒绝登记；如确需上传请转换格式后重试");
        }
    }

    /**
     * 读取文件头判定内容族。
     *
     * @return JPEG/PNG/GIF/BMP/PDF/ZIP/OLE2/RAR/GZ/BZ2/MP4/AVI/RMVB/TEXT/UNKNOWN
     */
    public static String detect(File file)
    {
        byte[] head = new byte[HEAD_LEN];
        int n;
        try (InputStream in = new FileInputStream(file))
        {
            n = in.read(head);
        }
        catch (IOException e)
        {
            throw new ServiceException("读取附件文件失败，无法完成内容校验");
        }
        if (n <= 0)
        {
            return "UNKNOWN";
        }
        if (startsWith(head, n, new int[]{0xFF, 0xD8, 0xFF}))
        {
            return "JPEG";
        }
        if (startsWith(head, n, new int[]{0x89, 0x50, 0x4E, 0x47}))
        {
            return "PNG";
        }
        if (startsWith(head, n, new int[]{0x47, 0x49, 0x46, 0x38}))
        {
            return "GIF";
        }
        if (startsWith(head, n, new int[]{0x42, 0x4D}))
        {
            return "BMP";
        }
        if (startsWith(head, n, new int[]{0x25, 0x50, 0x44, 0x46}))
        {
            return "PDF";
        }
        if (startsWith(head, n, new int[]{0x50, 0x4B, 0x03, 0x04})
                || startsWith(head, n, new int[]{0x50, 0x4B, 0x05, 0x06}))
        {
            return "ZIP";
        }
        if (startsWith(head, n, new int[]{0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1}))
        {
            return "OLE2";
        }
        if (startsWith(head, n, new int[]{0x52, 0x61, 0x72, 0x21}))
        {
            return "RAR";
        }
        if (startsWith(head, n, new int[]{0x1F, 0x8B}))
        {
            return "GZ";
        }
        if (startsWith(head, n, new int[]{0x42, 0x5A, 0x68}))
        {
            return "BZ2";
        }
        if (startsWith(head, n, new int[]{0x2E, 0x52, 0x4D, 0x46}))
        {
            return "RMVB";
        }
        // MP4：偏移 4 起 4 字节为 "ftyp"
        if (n >= 12 && head[4] == 'f' && head[5] == 't' && head[6] == 'y' && head[7] == 'p')
        {
            return "MP4";
        }
        // AVI：偏移 8 起 "AVI "
        if (n >= 12 && head[8] == 'A' && head[9] == 'V' && head[10] == 'I' && head[11] == ' ')
        {
            return "AVI";
        }
        return looksLikeText(head, n) ? "TEXT" : "UNKNOWN";
    }

    private static boolean startsWith(byte[] head, int n, int[] magic)
    {
        if (n < magic.length)
        {
            return false;
        }
        for (int i = 0; i < magic.length; i++)
        {
            if ((head[i] & 0xFF) != magic[i])
            {
                return false;
            }
        }
        return true;
    }

    /** 纯文本判定：无 NUL 字节且可被 UTF-8 解码（用于 txt） */
    private static boolean looksLikeText(byte[] head, int n)
    {
        for (int i = 0; i < n; i++)
        {
            if (head[i] == 0)
            {
                return false;
            }
        }
        try
        {
            StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(head, 0, n));
            return true;
        }
        catch (Exception e)
        {
            return false;
        }
    }
}

package com.fdzcxy.jwc.academic.support;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * PDF 中文字体定位工具。
 *
 * <p>Windows 开发机默认使用黑体；Linux 服务器没有 Windows 字体，因此按候选路径
 * 依次回退。部署时也可通过 {@code jwc.pdf.font-path} 显式指定，优先级最高。</p>
 */
public final class PdfFontSupport {

    /**
     * 未显式配置或配置路径不存在时的候选字体。
     * 仅列出 PDFBox 可直接加载的单字体 TTF，不列 TTC 字体集合。
     */
    private static final List<String> FALLBACK_PATHS = List.of(
            "C:/Windows/Fonts/simhei.ttf",
            "/usr/share/fonts/truetype/arphic-gbsn00lp/gbsn00lp.ttf",
            "/usr/share/fonts/truetype/arphic-gkai00mp/gkai00mp.ttf"
    );

    private PdfFontSupport() {
    }

    /**
     * 解析可用的中文字体文件。
     *
     * @param configuredPath 配置项 jwc.pdf.font-path 的值，可为空
     * @return 第一个存在且可读的字体文件
     * @throws IOException 所有候选路径均不存在时抛出，异常信息包含已尝试路径
     */
    public static File resolve(String configuredPath) throws IOException {
        List<String> candidates = new ArrayList<>();
        if (configuredPath != null && !configuredPath.isBlank()) {
            candidates.add(configuredPath.trim());
        }
        for (String path : FALLBACK_PATHS) {
            if (!candidates.contains(path)) {
                candidates.add(path);
            }
        }
        for (String path : candidates) {
            File file = new File(path);
            if (file.isFile() && file.canRead()) {
                return file;
            }
        }
        throw new IOException("未找到可用的中文字体，已尝试：" + String.join("、", candidates));
    }
}

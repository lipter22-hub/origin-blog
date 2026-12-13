package org.example.cmsadmin.modules.api.controller;

import org.example.cmsadmin.integration.content.ContentGateway;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.modules.article.dto.ArticleSitemapDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 公开 SEO 端点
 * <p>
 * 提供 sitemap.xml 和 robots.txt，帮助搜索引擎发现和索引文章内容。
 * 所有端点无需登录即可访问。
 * </p>
 */
@RestController
@RequiredArgsConstructor
public class PublicSeoController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    @Value("${seo.domain:https://example.com}")
    private String domain;

    private static final DateTimeFormatter W3C_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * 站点地图 XML
     * <p>
     * 列出所有已发布文章的 URL，供 Google/Bing/百度等搜索引擎爬虫使用。
     * </p>
     *
     * @return XML 格式的 sitemap
     */
    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemap() {
        // 阶段 1.10：改为走文章域的 Service。
        // 改造前这里 selectList 拉整行 Article（含正文 HTML、审计字段），
        // 实际只用到 id 和 publishTime 两个值。
        List<ArticleSitemapDTO> articles = contentGateway.listSitemapEntries();

        StringBuilder xml = new StringBuilder(2048);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        // 首页
        xml.append("  <url>\n");
        xml.append("    <loc>" + domain + "/</loc>\n");
        xml.append("    <changefreq>daily</changefreq>\n");
        xml.append("    <priority>1.0</priority>\n");
        xml.append("  </url>\n");

        // 文章详情页
        for (ArticleSitemapDTO a : articles) {
            xml.append("  <url>\n");
            xml.append("    <loc>" + domain + "/article/").append(a.getId()).append("</loc>\n");
            if (a.getPublishTime() != null) {
                xml.append("    <lastmod>").append(a.getPublishTime().format(W3C_FORMAT)).append("</lastmod>\n");
            }
            xml.append("    <changefreq>weekly</changefreq>\n");
            xml.append("    <priority>0.8</priority>\n");
            xml.append("  </url>\n");
        }

        xml.append("</urlset>");
        return ResponseEntity.ok(xml.toString());
    }

    /**
     * 爬虫规则文件
     * <p>
     * 告诉搜索引擎哪些路径可以抓取，哪些不允许。
     * </p>
     *
     * @return 文本格式的 robots.txt
     */
    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> robots() {
        String txt = """
                User-agent: *
                Allow: /
                Disallow: /write
                Disallow: /settings
                Disallow: /profile

                Sitemap: %s/sitemap.xml
                """.formatted(domain);
        return ResponseEntity.ok(txt);
    }
}

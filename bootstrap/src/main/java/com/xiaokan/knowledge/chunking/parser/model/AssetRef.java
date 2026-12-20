package com.xiaokan.knowledge.chunking.parser.model;

/**
 * 资产引用：指向图片等二进制资源的地址，挂在 ImageBlock 上随块元数据落地
 *
 * @param publicUrl 可访问的图片地址（外链或相对路径，原样保留）
 * @param mime      图片 MIME，按扩展名猜测，未知为 null
 */
public record AssetRef(String publicUrl, String mime) {
}

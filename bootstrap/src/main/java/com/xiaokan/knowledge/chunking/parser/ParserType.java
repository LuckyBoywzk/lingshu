package com.xiaokan.knowledge.chunking.parser;

/**
 * 解析器类型标识
 */
public enum ParserType {

    MARKDOWN("markdown"),
    CSV("csv"),
    EXCEL("excel"),
    TIKA("tika"),
    MINERU("mineru");

    private final String type;

    ParserType(String type) {
        this.type = type;
    }

    public String getType() {
        return type;
    }
}

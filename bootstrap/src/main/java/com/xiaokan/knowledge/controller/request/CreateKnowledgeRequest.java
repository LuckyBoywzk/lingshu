package com.xiaokan.knowledge.controller.request;

import lombok.Data;

@Data
public class CreateKnowledgeRequest {

    private String name;

    private String embeddingModel;

    private String collectionName;
}

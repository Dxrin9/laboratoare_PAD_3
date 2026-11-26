package com.lab3.common.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;

public class FormatAdapter {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ObjectMapper XML = new XmlMapper();

    public static ObjectMapper forContentType(String contentType) {
        if (contentType == null) return JSON;
        if (contentType.contains("xml")) return XML;
        return JSON;
    }

    public static ObjectMapper forAccept(String accept) {
        if (accept != null && accept.contains("xml")) return XML;
        return JSON;
    }

    public static <T> T parse(String body, String contentType, Class<T> clazz) throws Exception {
        return forContentType(contentType).readValue(body, clazz);
    }

    public static String serialize(Object obj, String accept) throws Exception {
        return forAccept(accept).writeValueAsString(obj);
    }
}
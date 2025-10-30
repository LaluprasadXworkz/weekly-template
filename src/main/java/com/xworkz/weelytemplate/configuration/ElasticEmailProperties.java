package com.xworkz.weelytemplate.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "elastic.email")
public class ElasticEmailProperties {

    private String apikey;
    private String baseurl;
    private Sender sender;

    public static class Sender {
        private String email;
        private String name;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public String getApikey() { return apikey; }
    public void setApikey(String apikey) { this.apikey = apikey; }
    public String getBaseurl() { return baseurl; }
    public void setBaseurl(String baseurl) { this.baseurl = baseurl; }
    public Sender getSender() { return sender; }
    public void setSender(Sender sender) { this.sender = sender; }
}
package org.example.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class HttpClientConfig {

    /**
     * 必须设置连接/读取超时：否则 DeepSeek 接口卡住时，请求会无限占用 Tomcat 线程，
     * 最终拖垮整个服务。超时后由 ApiExceptionHandler 返回友好的 502。
     */
    @Bean
    RestClient aiRestClient(RestClient.Builder builder, AiProperties properties,
            @Value("${ai.connect-timeout:10s}") Duration connectTimeout,
            @Value("${ai.read-timeout:90s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) connectTimeout.toMillis());
        requestFactory.setReadTimeout((int) readTimeout.toMillis());
        return builder
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }
}

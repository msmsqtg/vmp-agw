package com.vmp.agw.filters;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vmp.agw.utils.StringUtils;
import com.vmp.agw.utils.jwt.ImpAgentJwtUtil;
import com.vmp.agw.utils.jwt.ImpBmsJwtUtil;
import com.vmp.agw.utils.jwt.ImpUmsJwtUtil;
import com.vmp.agw.utils.vo.ImpAgwResultDTO;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Component
public class AuthFilter implements GlobalFilter, Ordered {
    private static final Logger logger = LoggerFactory.getLogger(AuthFilter.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    FilterUtils filterUtils;
    @Autowired
    ImpBmsJwtUtil impBmsJwtUtil;
    @Autowired
    ImpUmsJwtUtil impUmsJwtUtil;
    @Autowired
    ImpAgentJwtUtil impAgentJwtUtil;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        try{
            System.out.println("test1");
            //获取路由信息
            Route route = exchange.getAttribute(org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
            if (route != null) {
                // 获取路由 ID
                String routeId = route.getId();
                System.out.println("Route ID: " + routeId);
                List<String> userOrderMs = Arrays.asList("vmp-ums-route", "vmp-oms-route");
                if(routeId.equals("vmp-bms-route")){
                    //暂时没有token处理需求
                } else if(StringUtils.isInList(routeId,userOrderMs)){
                    //注册和登录接口不需要
                    ServerHttpRequest request = exchange.getRequest();
                    String uri = request.getPath().toString();
                    List<String> list = Arrays.asList("/vmp-ums/user/login",
                            "/vmp-ums/user/openid/login",
                            "/vmp-oms/team/purchase/product/sign",
                            "/vmp-oms/team/purchase/virtual/product/use/notify",
                            "/vmp-ums/getInvitationConfig");//去使用回调地址不要登录
                    // 可选的带token解析接口
                    List<String> optionalAuthList = Arrays.asList(
                            "/vmp-ums/getInvitationConfig"
                    );
                    if(StringUtils.isNotInListStream(uri,list)){
                        List<String> agent = Arrays.asList("/vmp-oms/team/up/agent/leader/list",
                                "/vmp-oms/team/up/agent/leader/detail",
                                "/vmp-oms/team/purchase/agent/order/product/list",
                                "/vmp-oms/team/purchase/agent/order/product/info",
                                "/vmp-oms/agent/sign/in/info",
                                "/vmp-oms/agent/sign/in/list",
                                "/vmp-oms/org/sign/in/list",
                                "/vmp-oms/org/sign/in/info",
                                "/vmp-oms/leader/sign/in/list");
                        Claims tokenParams;
                        if(StringUtils.isNotInListStream(uri,agent)){
                            String token = getToken(exchange);
                            logger.info("路由1:{},token{}",uri,token);
                            tokenParams = impUmsJwtUtil.parseToken(token);
                            String activityUserId = String.valueOf(tokenParams.get("activityUserId"));
                            String openid = (String) tokenParams.get("openid");
                            filterUtils.setUserId(exchange,activityUserId);
                            filterUtils.setRequestHeader(exchange,"openid",openid);
                        }else{
                            ServerHttpRequest req = exchange.getRequest();
                            String token = req.getHeaders().getFirst("cookieid");
                            logger.info("路由2:{},token{}",uri,token);
                            tokenParams = impAgentJwtUtil.parseToken(token);
                            String uid = String.valueOf(tokenParams.get("uid"));
                            String openid = (String) tokenParams.get("source_user_id");
                            String agentId = String.valueOf(tokenParams.get("agent_id"));
                            filterUtils.setUserId(exchange,uid);
                            filterUtils.setRequestHeader(exchange,"openid",openid);
                            filterUtils.setRequestHeader(exchange,"agentId",agentId);
                        }
                    } else if(StringUtils.isInList(uri, optionalAuthList)){
                        // 对于可选接口，如果有token则解析，没有则放行
                        try {
                            String token = getToken(exchange);
                            if (token != null && !token.isEmpty()) {
                                Claims tokenParams = impUmsJwtUtil.parseToken(token);
                                String activityUserId = String.valueOf(tokenParams.get("activityUserId"));
                                String openid = (String) tokenParams.get("openid");
                                filterUtils.setUserId(exchange, activityUserId);
                                filterUtils.setRequestHeader(exchange, "openid", openid);
                                logger.info("可选接口解析token成功: {}, userId: {}", uri, activityUserId);
                            }
                        } catch (Exception e) {
                            // token解析失败时不影响接口访问，只记录日志
                            logger.warn("可选接口token解析失败: {}", uri, e.getMessage());
                        }
                    }
                }
            }
            return chain.filter(exchange.mutate().request(exchange.getRequest()).build());
        }catch (ExpiredJwtException e){
            ImpAgwResultDTO dto = new ImpAgwResultDTO();
            dto.setCode("A0003");
            dto.setMsg(e.getMessage());
            return writeJsonResponse(exchange,dto);
        }catch (Exception e){
            ImpAgwResultDTO dto = new ImpAgwResultDTO();
            dto.setCode("A0003");
            dto.setMsg(e.getMessage());
            return writeJsonResponse(exchange,dto);
        }
    }

    public String getToken(ServerWebExchange exchange) throws Exception {
        //获取token
        ServerHttpRequest request = exchange.getRequest();
        String uri = request.getPath().toString();
        String token = request.getHeaders().getFirst("Authorization");
        if(Objects.equals(token, null)){
            throw new Exception("未登录");
        }
        token = (new StringUtils()).getReplacedString(token,"Bearer ");
        logger.info("网关获取uri:{},token:{}",uri,token);
        return token;
    }


    @Override
    public int getOrder() {
        return 1;
    }

    /**
     * 返回 JSON 数据
     *
     * @param exchange ServerWebExchange
     * @param data     返回的数据
     * @return Mono<Void>
     */
    public Mono<Void> writeJsonResponse(ServerWebExchange exchange, Object data) {
        // 获取 ServerHttpResponse
        ServerHttpResponse response = exchange.getResponse();

        // 设置响应头
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.setStatusCode(HttpStatus.OK);

        try {
            // 将数据转换为 JSON 字符串
            String json = objectMapper.writeValueAsString(data);

            // 将 JSON 字符串转换为字节数组
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

            // 创建 DataBuffer
            DataBuffer buffer = response.bufferFactory().wrap(bytes);

            // 写入响应体并返回
            return response.writeWith(Mono.just(buffer));
        } catch (JsonProcessingException e) {
            // 如果 JSON 转换失败，返回错误响应
            response.setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
            return response.setComplete();
        }
    }
}

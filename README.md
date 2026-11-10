# Java-microservice-app


```text
                 +-------------+
                 |   Client    |
                 +------+------+
                        |
                        v
       +-----------------------------------+
       |   API GATEWAY and Load Balancer   |
       +---------+-------------------------+                        
                        |
                        v
              +-------------------+
              |   Eureka Server   |
              +---------+---------+
                        |
                        v
      +----------------+----------------+
      |                |                |
      v                v                v

+-------------+  +-------------+  +-------------+
|  Products   |  |   Orders    |  |    Users    |
| Microservice|  | Microservice|  | Microservice|
+------+------+  +------+------+  +------+------+
       |                |                |
       |                |                |
 +-----+-----+    +-----+-----+    +-----+-----+
 | Instance1 |    | Instance1 |    | Instance1 |
 | :8081     |    | :8083     |    | :8085     |
 +-----------+    +-----------+    +-----------+

 +-----------+    +-----------+    +-----------+
 | Instance2 |    | Instance2 |    | Instance2 |
 | :8082     |    | :8084     |    | :8086     |
 +-----------+    +-----------+    +-----------+
```

Flow:
1. All the microservices are registered with Eureka Server, and they don't directly connect with api gateway.
2. Client send request to API Gateway.
3. API Gateway will check the Eureka Server for the available instances of the requested microservice.
4. API Gateway will use load-balancing to route the request to one of the available instances.
5. Before sending the request to the microservice, API gateway can do additional processing like validation, logging, routing by path rewriting etc.



**API-Gateway:** Spring Cloud API Gateway acts as the central entry point for client applications to access microservices running behind it[1][2]. It automatically retrieves microservice addresses from the **Eureka discovery service** and uses a built-in load balancer to distribute incoming HTTP requests evenly across available service instances.

### Core Architecture &amp; Request Flow
![API Gateway Architecture](https://i.imgur.com/Dms4gjx.png)

Based on the architecture diagram, a request flows through the gateway in the following steps:

1. **Gateway Client**: The client application sends an HTTP request to the gateway.
2. **Gateway Handler Mapping**: Receives the request and determines whether it matches any configured gateway route.
3. **Gateway Web Handler**: If a matching route is found, it directs the request through a route-specific **filter chain**.
4. **Filter Chain Execution**:
* **Pre-Filters**: Execute custom logic *before* the request reaches the target microservice (e.g., logging request details, reading HTTP headers, or validating JWT access tokens).
* **Proxied Service**: The request is forwarded to the target microservice via the Proxy Filter.
* **Post-Filters**: Execute logic *after* receiving the response back from the proxied service before returning it to the client (e.g., logging response details or modifying headers).




TO do:
1. run the rabbitmq and zipkin using the docker-compose file in the root directory of the project.
2. run the config-server from PhotoAppConfigServer 
3. run the eureka-server from PhotoAppDiscoveryServiceApplication




Question - Config-Server:
1. how is it getting the link for other apps like eureka-server and api-gatewayt etc?

Question - Api-Gateway:
1. why is it trying to connect http://localhost:8761/eureka/? 
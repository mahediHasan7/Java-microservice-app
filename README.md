# Java-microservice

# (add this later in architecture) implemented asynchronous communication between Order and Product services using RabbitMQ and event-driven Saga-style orchestration instead of synchronous Feign calls.

```
    ┌──────────────┐          ┌──────────────────┐         ┌──────────────────┐
    │   Git Repo   │┄┄┄┄┄┄┄┄┄►│  Config Server   │┄config┄►│  Eureka Server   │
    │ config files │          │  central config  │         │ service registry │
    └──────────────┘          └────────┬─────────┘         └─────┬────────────┘
 ┌┄ config ┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┘                         └┈ registry ┈┐
 ┆                                                                            ┊
 ┆                              ┌──────────────┐                              ┊
 ┆                              │    Client    │                              ┊
 ┆                              └──────┬───────┘                              ┊
 ┆                                     │ HTTP request                         ┊
 ┆                                     ▼                                      ┊
 ┆  ┌──────────────────────────────────────────────────────────────────────┐  ┊
 ┆  │                             API Gateway                              │  ┊
 ├┄►│    Route matching  •  JWT validation (custom filter)  •  Logging     │◄┄┤
 ┆  │                  Path rewriting  •  Load balancing                   │  ┊
 ┆  └──────────────────────────────────┬───────────────────────────────────┘  ┊
 ┆                                     │ discovers instances via Eureka       ┊
 ┆                                     ▼                                      ┊
 ┆  ┌─ Microservices ──────────────────────────────────────────────────────┐  ┊
 ┆  │ ═► Feign Client + Resilience4j: users-ws → albums-ws                 │  ┊
 ┆  │    albums-ws unavailable → breaker opens → users-ws returns fallback │  ┊
 ┆  │                                                                      │  ┊
 ┆  │   ┌────────────────┐     ┌────────────────┐     ┌────────────────┐   │  ┊
 ┆  │   │  users-ws #1   │     │   albums-ws    │     │  users-ws #2   │   │  ┊
 ┆  │   │   port 8081    │     │   port 8083    │     │   port 8082    │   │  ┊
 └┄►│   │ [Feign Client] │════►│                │◄════│ [Feign Client] │   │◄┄┘
    │   │ [Resilience4j] │     │                │     │ [Resilience4j] │   │
    │   │  [Micrometer]  │     │  [Micrometer]  │     │  [Micrometer]  │   │
    │   └───────┬────────┘     └───────┬────────┘     └───────┬────────┘   │
    │           │                      │                      │            │
    └─┰─────────┼──────────────────────┼──────────────────────┼────────────┘
      ┃         │                      │                      │
      ┃         └─────────────┐        │        ┌─────────────┘
      ┃                       │        │ traces │
      ┃                       ▼        ▼        ▼
      ┃                  ┌────────────────────────────┐
      ┃ logs             │           Zipkin           │
      ┃                  │ distributed tracing server │
      ┃                  └────────────────────────────┘
      ┃
      ┃
      ▼             ┌─ ELK stack 8.12.0 ───────────────────────────────────┐
    ┌──────────┐    │  ┌────────────┐    ┌───────────────┐    ┌──────────┐ │
    │Log files │━━━━┿━►│  Logstash  │━━━►│ Elasticsearch │◄━━━│  Kibana  │ │
    │  /logs   │    │  │5044 · 5000 │    │   port 9200   │    │port 5601 │ │
    └──────────┘    │  └────────────┘    └───────────────┘    └──────────┘ │
                    └──────────────────────────────────────────────────────┘

  ───►  request / call               ════►  Feign call + circuit breaker
  ┄┄┄►  config load                  ◄┄┤    Eureka register / discover
  ───▼  traces (Micrometer → Zipkin)  ━━━►  log shipping (files → ELK)
```



Flow:
1. First config-server starts and reads the configuration from git repository.
2. Eureka Server starts and sets login user and password from config-server.
3. API Gateway starts, reads its configuration from Config Server and connects to Eureka Server as a client, so it can look up the running instances of each microservice by name and load-balance requests across them.
4. All the microservices are registered as clients with Eureka Server, and they don't directly connect with api gateway.
5. Client send request to API Gateway.
6. API Gateway will check the Eureka Server for the available instances of the requested microservice. 
7. In API Gateway yml file, we have used gateway routes to route the request to the requested microservice.
8. API Gateway will use load-balancing to route the request to one of the available instances.
9. Before sending the request to the microservice, API gateway can do additional processing like validation, logging, routing by path rewriting etc. 
10. Api gateway will create a custom gateway filter and validate jwt access token and then forward the request to the requested microservice.
11. when from users-ws microservice we call albums-ws microservice, resilience4j library is used to implement circuit breaker pattern to handle failures gracefully. If albums-ws microservice is down, users-ws microservice will return a fallback response instead of throwing an error.
12. For distributed tracing and observability, Micrometer and Zipkin are used.
    * Micrometer creates and propagates Trace IDs between services and collects metrics like request duration, error rates, and throughput. It also integrates with Spring Boot Actuator to expose these metrics via HTTP endpoints.
    * Zipkin shows the entire request path and timing of each microservice involved in processing the request.
13. For centralized logging, Logstash is used to collect logs from all microservices and ship them to Elasticsearch. Kibana is used to visualize and analyze the logs stored in Elasticsearch.



**API-Gateway:** Spring Cloud API Gateway acts as the central entry point for client applications to access microservices running behind it. It automatically retrieves microservice addresses from the **Eureka discovery service** and uses a built-in load balancer to distribute incoming HTTP requests evenly across available service instances.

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
4. run the api-gateway from ApiGateway
5. run the microservices from PhotoAppApiUserApplication, PhotoAppAlbumsApplication etc



### Config-Server:

1. Config Server starts.
2. Config Server reads configurations from Git repository.
3. Products Service, Orders Service, etc. start.
4. Each microservice contacts Config Server and downloads its configuration.
5. Downloaded configuration overrides local application.properties.
6. Microservice starts using the fetched configuration.
7. Microservice registers itself with Eureka Server.

8. If a microservice's properties file has:
```
    spring.cloud.config.name=users-ws
    spring.profiles.active=git
```
and config-server has these properties files in the git repository then the priority order of the properties files will be as follows:
```
users-ws-git.properties    ← highest priority
users-ws.properties
application.properties     ← lowest priority
```

* If a microservice needs to refresh its configuration, it can send a POST request to the Bus refresh endpoint (POST /actuator/busrefresh) to trigger a reload of the configuration from the Git repository. 
  -  Actuator Handling: The Spring Boot Actuator endpoint receives the request, authenticates it via Spring Security, and initiates the bus refresh event.
  -  Message Publishing: The Config Server uses Spring Cloud Bus AMQP to wrap this refresh event and publishes it as a message to the message broker using AMQP protocol (RabbitMQ running on localhost:5672).
  -  Broker Distribution: RabbitMQ acts as the AMQP broker and routes the message through its `exchange/queues` and broadcasts(fanout exchange) it to all connected microservices subscribed to the bus.
  - Client Reception & Refresh: Each client microservice receives the message, pulls the updated configuration from the Config Server, and refreshes its local beans dynamically without requiring a full application restart.esh Configuration.




### Discovery Service (Eureka Server):
1. the login user and password for eureka server set in the application.properties retrieved from config-server.







### API Gateway:
1. How does the API Gateway know about the available microservices and their instances?
   - The API Gateway uses Eureka Server to discover available microservices and their instances. It queries Eureka Server for the registered services and retrieves their addresses.
   - HOW?



### Actuator Endpoints:
   Enabling various Spring Boot Actuator endpoints over the web for application monitoring and diagnostics.

* **`beans`:** Displays a complete list of all Spring beans registered in your application's Spring Application Context (including their scopes, types, and dependencies).


* **`health`:** Provides application health status information (such as database connectivity, disk space, and custom health indicators).


* **`mappings`:** Shows a comprehensive list of all `@RequestMapping` paths and endpoints mapped across your controllers, along with their handler methods.


* **`httpexchanges`:** Tracks and displays information about recent HTTP request-response exchanges processed by the application (useful for debugging and inspecting recent API traffic).


---

### Questions

#### Config-Server:
1. how is it getting the link for other apps like eureka-server and api-gatewayt etc?

#### Api-Gateway:
1. why is it trying to connect http://localhost:8761/eureka/?   
   The Eureka Server runs on port 8761 by default,if we dont specify the eureka server url in properties file of api-gateway, it will call the default url http://localhost:8761/eureka/ to get the list of registered microservices and their instances.
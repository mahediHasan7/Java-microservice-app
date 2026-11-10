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

1. run the rabbitmq and zipkin using the docker-compose file in the root directory of the project.
2. run the config-server from PhotoAppCondigServerApplication 
3. run the eureka-server from PhotoAppDiscoveryServiceApplication
4. 
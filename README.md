# 生物信息学多模块计算调度系统

这是一个面向生物信息学的分布式计算系统，用于处理大规模基因序列数据分析。

## 系统架构

### 模块组成

1. **API 网关与任务分发模块** (Go/Gin)
   - 接收 FASTQ 基因序列大文件切片上传
   - 文件持久化存储
   - 生成任务 ID 并写入 RabbitMQ 队列

2. **分布式核心计算模块** (Java/Spring Boot)
   - 多节点部署，从 RabbitMQ 队列消费任务
   - 通过 JNI 调用 C++ 动态链接库
   - 执行 Smith-Waterman 局部比对算法
   - 筛选突变位点并生成 VCF 格式数据

3. **结果聚合与持久化模块** (Java/Spring Boot)
   - 垂直规约合并多节点 VCF 数据
   - PostgreSQL 数据持久化
   - RESTful API 提供多维筛选查询

### 技术栈

- **消息队列**: RabbitMQ
- **数据库**: PostgreSQL
- **容器化**: Docker + Docker Compose
- **API 文档**: Swagger/OpenAPI

## 快速开始

### 环境要求

- Docker 20.10+
- Docker Compose 2.0+

### 启动系统

```bash
docker-compose up -d
```

### 服务端口

| 服务 | 端口 | 说明 |
|------|------|------|
| API 网关 | 8080 | 文件上传与任务分发 |
| 结果聚合服务 | 8081 | VCF 数据查询 API |
| RabbitMQ 管理界面 | 15672 | 用户名: admin, 密码: admin123 |
| PostgreSQL | 5432 | 数据库 |

## API 使用说明

### 1. 上传 FASTQ 文件

```bash
curl -X POST http://localhost:8080/api/v1/upload \
  -F "file=@sample.fastq" \
  -F "chunk_index=0" \
  -F "total_chunks=1"
```

响应:
```json
{
  "task_id": "550e8400-e29b-41d4-a716-446655440000",
  "file_name": "sample.fastq",
  "chunk_index": 0,
  "total_chunks": 1,
  "status": "QUEUED"
}
```

### 2. 查询任务状态

```bash
curl http://localhost:8081/api/v1/tasks/{task_id}
```

### 3. 多维筛选 VCF 记录

```bash
curl "http://localhost:8081/api/v1/vcf?chrom=chr1&posMin=1000&posMax=2000&variantType=SNP&qualMin=30"
```

### 4. 导出 VCF 文件

```bash
curl -o results.vcf http://localhost:8081/api/v1/vcf/export/{task_id}
```

### 5. API 文档

访问 Swagger UI: `http://localhost:8081/swagger-ui.html`

## 目录结构

```
.
├── api-gateway/              # Go/Gin API 网关
│   ├── main.go
│   ├── config/
│   ├── internal/
│   │   ├── handler/
│   │   ├── rabbitmq/
│   │   └── storage/
│   └── Dockerfile
├── compute-engine/           # Java/Spring Boot 计算引擎
│   ├── pom.xml
│   └── src/main/java/com/bioinf/compute/
│       ├── config/
│       ├── consumer/
│       ├── model/
│       ├── repository/
│       ├── service/
│       └── util/
├── result-aggregator/        # Java/Spring Boot 结果聚合
│   ├── pom.xml
│   └── src/main/java/com/bioinf/aggregator/
│       ├── config/
│       ├── controller/
│       ├── dto/
│       ├── model/
│       ├── repository/
│       └── service/
├── shared/
│   └── cpp-lib/              # C++ Smith-Waterman 算法库
│       ├── SmithWaterman.h
│       ├── SmithWaterman.cpp
│       └── Makefile
├── deploy/
│   └── init.sql              # 数据库初始化脚本
└── docker-compose.yml
```

## 本地开发

### 编译 C++ 库

```bash
cd shared/cpp-lib
make
```

### 构建计算引擎

```bash
cd compute-engine
mvn package
```

### 构建结果聚合服务

```bash
cd result-aggregator
mvn package
```

### 运行 API 网关

```bash
cd api-gateway
go mod tidy
go run main.go
```

## 数据库表结构

### tasks 表
存储任务信息和状态

### vcf_records 表
存储变体调用记录，包含标准 VCF 字段

### task_results 表
存储任务聚合统计结果

## 关键修复与优化

### Go 网关优化
- **上传体积限制**: 已放开至 2GB (`MaxMultipartMemory = 2 << 30`)
- **分片上传逻辑**: 
  - 支持 `upload_id` 会话管理，同一文件的多个分片共享同一会话
  - 自动检测所有分片上传完成，自动合并文件
  - 支持上传进度查询 (`GET /api/v1/uploads/:upload_id/status`)
  - 支持手动触发合并 (`POST /api/v1/upload/complete`)
  - 线程安全的会话管理，使用 `sync.RWMutex` 和 `sync.Mutex` 保护并发访问
  - 自动清理临时分片文件
- **新增中间件**: 
  - CORS 中间件，支持跨域请求
  - 请求日志中间件，记录请求耗时和状态码

### JNI 内存管理优化
- **Cleaner 机制**: 使用 Java 9+ 的 `java.lang.ref.Cleaner` 自动管理堆外内存
- **双重保险**: 
  - 实现 `AutoCloseable` 接口，支持 try-with-resources
  - `@PreDestroy` 注解确保 Spring Bean 销毁时释放资源
  - `AtomicBoolean` 防止重复关闭
- **C++ 端优化**:
  - 所有 JNI 局部引用 (`jstring`, `jobject`, `jclass`) 都显式调用 `DeleteLocalRef` 释放
  - 添加 `releaseNativeMemory` 原生方法，清理所有缓存资源
  - 线程安全的缓存管理，使用 `std::mutex` 保护
  - 空指针检查，防止 JNI 调用崩溃

## 扩展说明

## 变异位点热度动态统计

### 功能说明
系统新增了变异位点热度动态统计功能，实现：
1. **实时 Prometheus 指标同步**：写入 PostgreSQL 的同时自动同步到 Prometheus
2. **定时统计任务**：每 30 秒更新一次基因区域统计数据
3. **多维度统计**：支持按基因区域、变异类型、染色体等维度统计
4. **热度排名**：自动识别变异热点区域

### 预置监控基因区域
系统默认监控以下关键癌症相关基因：
- **BRCA1** (chr17: 43044295-43125483) - 乳腺癌1基因
- **BRCA2** (chr13: 32315086-32400266) - 乳腺癌2基因
- **TP53** (chr17: 7668402-7687490) - 肿瘤抑制基因
- **EGFR** (chr7: 55019017-55211628) - 表皮生长因子受体
- **KRAS** (chr12: 25205246-25250929) - KRAS原癌基因

### API 接口

#### 1. 获取热度统计总览
```bash
curl http://localhost:8081/api/v1/heatmap
```

#### 2. 获取特定基因区域详情
```bash
curl http://localhost:8081/api/v1/heatmap/region/BRCA1
```

响应:
```json
{
  "geneName": "BRCA1",
  "chrom": "chr17",
  "startPos": 43044295,
  "endPos": 43125483,
  "variantCount": 156,
  "snpCount": 120,
  "indelCount": 36,
  "frequency": 0.019,
  "avgQuality": 35.6,
  "variantTypeDistribution": {
    "SNP": 120,
    "INS": 18,
    "DEL": 18
  },
  "positionDistribution": [
    {"startPos": 43044295, "endPos": 43048354, "count": 12},
    {"startPos": 43048355, "endPos": 43052414, "count": 8}
  ]
}
```

#### 3. 获取热度排名
```bash
curl "http://localhost:8081/api/v1/heatmap/hotspots?limit=5"
```

#### 4. 多基因比较
```bash
curl "http://localhost:8081/api/v1/heatmap/compare?genes=BRCA1,BRCA2,TP53"
```

#### 5. 手动刷新统计
```bash
curl -X POST http://localhost:8081/api/v1/heatmap/refresh
```

#### 6. Prometheus 指标端点
```bash
curl http://localhost:8081/actuator/prometheus
```

### Prometheus 指标列表
| 指标名称 | 说明 |
|----------|------|
| `bioinf_variants_total` | 总变异数 |
| `bioinf_tasks_total` | 总任务数 |
| `bioinf_gene_region_variants_total` | 基因区域累计变异数 |
| `bioinf_gene_region_variants_current` | 基因区域当前变异数 |
| `bioinf_variant_type_total` | 按变异类型统计 |
| `bioinf_chromosome_variants_total` | 按染色体统计 |

### 配置说明
在 `application.yml` 中自定义监控基因区域：
```yaml
app:
  heatmap:
    update-interval: 30000  # 统计更新间隔（毫秒）
  gene-regions:
    regions:
      - name: CUSTOM_GENE
        chrom: chr1
        startPos: 1000000
        endPos: 2000000
        description: Custom gene description
```

## 扩展说明

- **计算节点扩展**: 修改 `docker-compose.yml` 中 `compute-engine` 的 `replicas` 数量
- **自定义参考基因组**: 设置 `REFERENCE_GENOME` 环境变量
- **性能调优**: 调整 RabbitMQ `prefetch` 和 Hikari 连接池配置
- **上传大小调整**: 修改 `api-gateway/main.go` 中的 `MaxMultipartMemory` 值

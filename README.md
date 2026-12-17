# 合同审查

用模型定位条款，用规则给合同风险分级，并留下可核对的审查记录。

本仓库是 [moonligh](https://moonligh.cn/) 的个人开源项目，采用 [Apache-2.0](LICENSE) 许可证。

## 概述

第一期由代码切分条款并优先抽取确定性实体，模型只对候选条款做受约束的语义判断；规则负责风险分级和红线判定。审查分成三个独立阶段：规则判定、条款修订、签核。每一步记录执行阶段、引用的产物和内容哈希，方便事后核对有没有被改过。

规则使用仓库自带的示例集，可以整份替换。真实客户合同不进入仓库。

背景、GitHub 参考项目各自借鉴什么、以及因此定下的方案，写在 [合同审查最终方案](docs/合同审查最终方案.md)。模块、字段和判定规则见 [合同审查系统设计](docs/合同审查系统设计.md)，HTTP 请求响应、错误码和 OpenAPI 见 [合同审查接口设计](docs/合同审查接口设计.md)，数字枚举、自增主键、表结构和索引见 [合同审查数据字典与数据库设计](docs/合同审查数据字典与数据库设计.md)。调研当日的对照留在 [企业级合同审查：同类项目调研与方案](docs/企业级合同审查-同类项目调研与方案.md)。相对第一期设计还缺的检查行为，列在 [合同审查检查缺口](docs/合同审查检查缺口.md)。每条缺口可以照用的实现，写在 [合同审查检查可复用方案](docs/合同审查检查可复用方案.md)。

## 状态

接口第一轮已落地：25 个固定路径 HTTP 接口、TXT/DOCX 解析、确定性示例规则、修订/签核/导出，以及规则包和法条快照治理。单元测试使用内存存储；非 `test` 配置走 MyBatis + MySQL，启动时建表并写入 `example-sale` 规则包。

## 功能范围

- 定位条款并抽取主体、期限、金额等实体
- 按示例规则完成高、中、低分级和红线判定
- 把规则判定、条款修订、签核拆成三个接口
- 记录执行阶段、引用产物和内容哈希

## 技术选择

与挂号助手完全同一套运行时与依赖版本。模型接入走 `platform-model`，不单独引入 Spring AI。

- JDK 21
- Spring Boot 4.1.1
- moonligh-platform 1.0.0（platform-common / security / redis / mq / observability / model / job）
- MyBatis Spring Boot Starter 4.0.1
- MySQL 8.0.46
- Redis 8.2.10 + Redisson 4.3.0
- RocketMQ 5.5.1，Java 客户端 rocketmq-spring 2.3.6
- XXL-JOB 3.4.2
- Resilience4j 2.3.0

确定性解析器负责第一期实体抽取，规则引擎负责分级和红线；模型调用只出现在 `StructuredModel` 适配器，底层经 `platform-model`。MySQL 保存执行阶段、引用产物和内容哈希。三个阶段通过独立接口衔接。

统一返回、错误码、Trace、Bearer 鉴权、Redis 和 RocketMQ 适配沿用同系列仓库的 `moonligh-platform`。公共接口使用 `/api/contract-review` 前缀和固定资源路径，不使用资源 id 路径参数。资源 ID 为 `int64`；业务枚举只传数字编码。

## 目录

```text
contract-review-api/          # DTO 与数字枚举
contract-review-service/     # 启动入口、Entity、Mapper、SchemaMapper
docs/                        # 方案、接口、数据字典与 OpenAPI
```

Java 包名是 `com.moonligh.contract`。

## 数据

示例合同和规则由仓库自带。真实客户合同、成交文本和内部审查标准不进入仓库。

## 路线图

- [x] 定位条款并抽取主体、期限、金额等实体
- [x] 按示例规则完成高、中、低分级和红线判定
- [x] 把规则判定、条款修订、签核拆成三个接口
- [x] 记录执行阶段、引用产物和内容哈希
- [x] 补齐构建文件、启动入口和示例
- [x] 为核心路径补测试
- [ ] 审查流水线改为独立作业推进（当前创建审查后进程内同步判定）

## 声明

本项目提供的是合同信息整理，不能替代律师审查或正式法律意见。

## 系列仓库

- `registration-assistant`：导诊挂号助手
- `report-interpreter`：报告解读
- `nutritionist`：饮食方案
- `case-analysis`：案情分析

## 参与贡献

贡献方式见 [CONTRIBUTING.md](CONTRIBUTING.md)，行为准则见 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。安全问题见 [SECURITY.md](SECURITY.md)，请不要把漏洞细节写进公开 Issue。

## 许可证

Copyright 2026 moonligh

本项目使用 Apache License 2.0，全文见 [LICENSE](LICENSE)。

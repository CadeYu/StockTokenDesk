# StockTokenDesk

面向 RHJ Stock Tokens 的市场工作台。以股票为入口，提供资产搜索、Uniswap 池报价及历史成交分析。

本地开发运行两个进程：IDEA 启动 `CatalogApplication` 提供 Java API（8080），再在 `frontend/` 下执行 `npm ci` 和 `npm run dev` 打开独立前端（3000）。搜索资产后，报价、钱包、LP 分析与 SEC 事件对照都在同一个市场页中。[前端架构、环境配置与浏览器验收](docs/architecture/frontend.md)

使用 Java 21 和 Maven，从仓库根目录运行单元测试：

```sh
mvn -f backend/pom.xml test
```

数据库配置、目录导入和浏览器验收步骤见[项目进度](docs/project/progress.md)。完整池发现研究归档 `creation-events.jsonl.gz` 单独保存在本地，重建全量研究结果时需要自行提供该归档。常规测试使用仓库内的精简事件样本。

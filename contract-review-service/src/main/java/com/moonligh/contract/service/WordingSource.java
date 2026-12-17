package com.moonligh.contract.service;

/** 录好的措辞改写。生产不配置时不调用。 */
@FunctionalInterface
interface WordingSource {

    /**
     * 按模板文本给出改写。
     *
     * @param templateText 模板已经生成的文本
     * @return 改写
     */
    String rewrite(String templateText);
}

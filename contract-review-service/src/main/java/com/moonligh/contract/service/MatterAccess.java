package com.moonligh.contract.service;

import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;

/** 事项读取和写入的账号判断。 */
final class MatterAccess {
    private MatterAccess() {
    }

    /**
     * 创建人或被授权账号可以读取。
     *
     * @param store 仓储
     * @param matterId 事项
     * @param accountId 当前账号
     * @return 可以读取时为 true
     */
    static boolean canRead(ContractRepository store, long matterId, String accountId) {
        MatterDetail matter = store.findMatter(matterId);
        if (matter == null || accountId == null) {
            return false;
        }
        // 创建人始终可读。被授权账号只增加读取，不增加修改。
        return accountId.equals(matter.getCreatedBy()) || store.isGranted(matterId, accountId);
    }

    /**
     * 只有创建人可以修改。
     *
     * @param store 仓储
     * @param matterId 事项
     * @param accountId 当前账号
     * @return 可以修改时为 true
     */
    static boolean canWrite(ContractRepository store, long matterId, String accountId) {
        MatterDetail matter = store.findMatter(matterId);
        return matter != null && accountId != null && accountId.equals(matter.getCreatedBy());
    }
}

package com.ec.platform.audit;

public enum AdminAction {
    DISABLE_USER("禁用账号"),
    RESTORE_USER("恢复账号"),
    RESET_PASSWORD("重置密码"),
    CREATE_MERCHANT("创建商家账号"),
    CREATE_SHOP("创建店铺"),
    UPDATE_SHOP("编辑店铺"),
    DISABLE_SHOP("停用店铺"),
    ENABLE_SHOP("启用店铺"),
    CREATE_CATEGORY("新增分类"),
    UPDATE_CATEGORY("编辑分类"),
    FORCE_OFF_PRODUCT("强制下架商品"),
    RESTORE_PRODUCT("恢复商品"),
    HIDE_REVIEW("隐藏评价"),
    HANDLE_REPORT("处理举报");

    private final String label;

    AdminAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

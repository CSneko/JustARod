package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

/*
我没试过...
 */
public class BindingRopeItem extends AbstractBDSMItem {
    public BindingRopeItem(Properties properties) {
        super(
                properties,
                BDSMable::getBundled,
                BDSMable::setBundled,
                "对方已经有封禁绳了哦~",
                "成功插入封禁绳~"
        );
    }
}

package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

public class ShacklesItem extends AbstractBDSMItem {
    public ShacklesItem(Properties properties) {
        super(
                properties,
                BDSMable::getShackled,
                BDSMable::setShackled,
                "对方已经有脚镣了哦~",
                "成功插入脚镣~"
        );
    }
}

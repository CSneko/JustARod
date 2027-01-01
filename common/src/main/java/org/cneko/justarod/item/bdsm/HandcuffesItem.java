package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

/*
大哥哥，喝茶~
 */
public class HandcuffesItem extends AbstractBDSMItem {
    public HandcuffesItem(Properties properties) {
        super(
                properties,
                BDSMable::getHandcuffed,
                BDSMable::setHandcuffed,
                "对方已经有手铐了哦~",
                "成功插入手铐~"
        );
    }
}

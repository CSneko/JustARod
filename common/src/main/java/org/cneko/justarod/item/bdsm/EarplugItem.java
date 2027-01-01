package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

/*
喂喂，你还在想什么不正经的用途呢
 */
public class EarplugItem extends AbstractBDSMItem {
    public EarplugItem(Properties properties) {
        super(
                properties,
                BDSMable::getEarplug,
                BDSMable::setEarplug,
                "对方已经有耳塞了哦~",
                "成功插入耳塞~"
        );
    }
}

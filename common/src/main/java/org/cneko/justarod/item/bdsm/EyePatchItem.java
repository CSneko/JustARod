package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

public class EyePatchItem extends AbstractBDSMItem {
    public EyePatchItem(Properties properties) {
        super(
                properties,
                BDSMable::getEyePatch,
                BDSMable::setEyePatch,
                "对方已经有眼罩了哦~",
                "成功插入眼罩~"
        );
    }
}

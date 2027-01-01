package org.cneko.justarod.item.bdsm;

import net.minecraft.world.item.Item;
import org.cneko.justarod.entity.BDSMable;

/*
听说你们小南梁喜欢这个？
 */
public class NoMatingPlz extends AbstractBDSMItem {
    public NoMatingPlz(Item.Properties properties) {
        super(
                properties,
                BDSMable::getNoMatingPlz,
                BDSMable::setNoMatingPlz,
                "对方已经有繁殖锁定~",
                "成功插入禁止繁殖锁定~"
        );
    }
}

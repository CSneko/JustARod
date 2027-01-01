package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

public class ElectricShockDeviceItem extends AbstractBDSMItem {
    public ElectricShockDeviceItem(Properties properties) {
        super(
                properties,
                BDSMable::getElectricShock,
                BDSMable::setElectricShock,
                "对方已经有电击器了哦~",
                "成功插入电击器~",
                20 * 60 * 20
        );
    }
}

package org.cneko.justarod.item.bdsm;

import org.cneko.justarod.entity.BDSMable;

/*
这个的话... 名字叫禁言口罩吧... 其实就是... 口求
戴上去的话... 根本说不出话诶，哼哼唧唧的♡
对方看来的话，甚至还有点... 可爱呢？
哎呀，戴久了要流口水的喵~
 */
public class BallMouthItem extends AbstractBDSMItem {
    public BallMouthItem(Properties properties) {
        super(
                properties,
                BDSMable::getBallMouth,
                BDSMable::setBallMouth,
                "对方已经有禁言口罩了哦~",
                "成功插入禁言口罩~"
        );
    }
}

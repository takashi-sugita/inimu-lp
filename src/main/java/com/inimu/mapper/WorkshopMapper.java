package com.inimu.mapper;

import com.inimu.entity.Workshop;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 有効な体験プランを取得する。 */
@Mapper
public interface WorkshopMapper {
    List<Workshop> findActive();
    Workshop findById(@Param("id") long id);
    Workshop findActiveForUpdate(@Param("id") long id);
}

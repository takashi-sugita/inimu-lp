package com.inimu.mapper;

import com.inimu.entity.Reservation;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 予約の永続化。更新・削除はversionで競合を検出する。 */
@Mapper
public interface ReservationMapper {
    int insert(Reservation reservation);
    Reservation findById(@Param("id") long id);
    Reservation findByDraftToken(@Param("draftToken") String draftToken);
    Reservation findByIdForUpdate(@Param("id") long id);
    List<Reservation> search(@Param("id") Long id, @Param("date") LocalDate date,
            @Param("sort") String sort, @Param("direction") String direction);
    int update(Reservation reservation);
    int delete(@Param("id") long id, @Param("version") int version);
}

-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title, r.name as room_name, s.start_time, s.available_seats
from showtimes s
         join movies m on m.id = s.movie_id
         join rooms r on r.id = s.room_id
where cast(s.start_time as time) >= '18:00:00'
  and cast(s.start_time as time) <= '23:59:59'
  and s.available_seats >= 1
order by s.start_time asc, r.name asc;
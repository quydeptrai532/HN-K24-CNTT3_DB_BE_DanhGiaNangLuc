-- F2. Số phim và số vé theo thể loại (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select  m.genre, count(DISTINCT m.id) as so_phim, coalesce(SUM(b.quantity), 0) as  so_ve
from movies  m
         left join showtimes  st
                   on st.movie_id = m.id
         left join bookings  b
                   on b.showtime_id = st.id
                       and b.status = 'CONFIRMED'
group by m.genre
order by so_ve desc , m.genre asc ;


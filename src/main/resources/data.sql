-- 見本の部屋（架空）。既に在る時は入れない
insert into room (id, name, capacity) select 1, '会議室A', 6  where not exists (select 1 from room where id = 1);
insert into room (id, name, capacity) select 2, '会議室B', 12 where not exists (select 1 from room where id = 2);

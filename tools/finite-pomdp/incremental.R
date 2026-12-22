# External stationary comparison. Encode the nine reference models separately.
library(pomdpSolve)
stopifnot(as.character(packageVersion("pomdpSolve"))=="1.0.7")
options(digits=17)
print(sessionInfo())
matrix_rows <- function(x) apply(x,1,function(v) paste(sprintf("%.12f",v),collapse=" "))
for(i in -1:7){
  file <- if(i < 0) "tiger4" else paste0("station",i)
  if (i < 0) {
    h <- 4
    prior <- c(.5,.5)
    lines <- c("discount: 0.75","values: reward","states: 2","actions: 3","observations: 2",
               "start: 0.5 0.5","T: 0","identity","T: 1","uniform","T: 2","uniform",
               "O: 0","0.85 0.15","0.15 0.85","O: 1","uniform","O: 2","uniform",
               "R: 0 : * : * : * -1","R: 1 : 0 : * : * -100","R: 1 : 1 : * : * 10",
               "R: 2 : 0 : * : * 10","R: 2 : 1 : * : * -100")
  } else {
    h <- if(i %% 2 == 0) 2 else 3
    prior <- c(i+1,9-i)/10
    ta <- matrix(c(.8,.3,.2,.7),2)
    tb <- matrix(c(.25,.6,.75,.4),2)
    accuracy <- c(.6,.7,.8,.9)[i %% 4+1]
    lines <- c(if(i<4) "discount: 0.5" else "discount: 0.75",
               "values: reward","states: 2","actions: 2","observations: 2",
               paste("start:",paste(prior,collapse=" ")),
               "T: 0",matrix_rows(if(h==2) ta else tb),
               "T: 1",matrix_rows(if(h==2) tb else ta),
               "O: 0",matrix_rows(matrix(c(accuracy,1-accuracy,1-accuracy,accuracy),2)),
               "O: 1","0.7 0.3","0.3 0.7","R: 0 : 0 : * : * 3","R: 0 : 1 : * : * -2",
               "R: 1 : 0 : * : * -1",paste("R: 1 : 1 : * : *",2+i%%3))
  }
  stopifnot(!file.exists(paste0(file,".POMDP")))
  writeLines(lines,paste0(file,".POMDP"))
  status <- pomdp_solve(paste0(file,".POMDP"),list(method="incprune",horizon=h,
                       epsilon=1e-10,lp_epsilon=1e-10,stop_criteria="exact",save_all=TRUE,
                       rand_seed="13:57:91",o=file))
  stopifnot(status==0)
  v <- read_alpha_file(paste0(file,".alpha"))
  pg <- read_pg_file(paste0(file,".pg"))
  scores <- drop(v %*% prior)
  stopifnot(nrow(v)==nrow(pg), all(is.finite(scores)))
  k <- which.max(scores)
  cat(sprintf("CONTROL %s %d %d %.17g %d\n",file,h,nrow(v),scores[k],pg$A[k]-1))
}
